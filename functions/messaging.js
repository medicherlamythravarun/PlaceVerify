const {createHash} = require('node:crypto');
const {getMessaging} = require('firebase-admin/messaging');
const {onSchedule} = require('firebase-functions/v2/scheduler');

const digest = text => createHash('sha256').update(text).digest('hex');
const validToken = token => typeof token === 'string' && token.length >= 20 && token.length <= 4096 && !/\s/.test(token);
const invalidCode = code => ['messaging/registration-token-not-registered', 'messaging/invalid-registration-token'].includes(code);
const retryableCode = code => ['messaging/internal-error', 'messaging/server-unavailable', 'messaging/unknown-error', 'messaging/quota-exceeded'].includes(code);
const wait = ms => new Promise(resolve => setTimeout(resolve, ms));

async function sendTokens(messaging, tokenDocs, title, body, data, remove) {
  let delivered = 0, failed = 0;
  for (let start = 0; start < tokenDocs.length; start += 500) {
    let pending = tokenDocs.slice(start, start + 500);
    for (let attempt = 0; attempt < 3; attempt++) {
      let response;
      try {
        response = await messaging.sendEachForMulticast({tokens: pending.map(d => d.data().token),
          notification: {title, body}, data: {route: 'notifications', ...data},
          android: {notification: {channelId: 'placement_updates'}}});
      } catch (error) {
        if (attempt === 2 || !retryableCode(error.code)) throw error;
        await wait(250 * (attempt + 1));
        continue;
      }
      if (response.responses.length !== pending.length) throw new Error('FCM response count mismatch');
      const retry = [];
      for (let i = 0; i < pending.length; i++) {
        const result = response.responses[i];
        if (result.success) delivered++;
        else if (invalidCode(result.error?.code)) await remove(pending[i].ref);
        else if (retryableCode(result.error?.code) && attempt < 2) retry.push(pending[i]);
        else failed++;
      }
      pending = retry;
      if (!pending.length) break;
      await wait(250 * (attempt + 1));
    }
  }
  return {delivered, failed};
}

module.exports = ({db, getAuth, assertActive, onCall, onDocumentCreated, onDocumentUpdated, HttpsError, FieldValue, region, messaging = getMessaging()}) => {
  const tokens = db.collection('deviceTokens');
  const notes = db.collection('notifications');
  const controls = db.collection('accountControls');

  async function putNote(eventId, uid, collegeId, title, message, type, driveId = '') {
    if (!uid || !collegeId) return;
    await notes.doc(digest(`${eventId}|${uid}`)).create({userId: uid, collegeId, title, message, type, driveId,
      time: new Date().toISOString(), isRead: false}).catch(error => {
      if (error.code !== 6 && error.code !== 'already-exists') throw error;
    });
  }
  async function collegeStudents(collegeId, callback) {
    let cursor;
    do {
      let query = db.collection('users').where('collegeId', '==', collegeId).orderBy('__name__').limit(200);
      if (cursor) query = query.startAfter(cursor);
      const page = await query.get();
      for (const doc of page.docs) {
        const user = await getAuth().getUser(doc.id).catch(error => error.code === 'auth/user-not-found' ? null : Promise.reject(error));
        if (!user || user.disabled || user.customClaims?.collegeId !== collegeId || user.customClaims?.role !== 'STUDENT') continue;
        const control = await controls.doc(doc.id).get();
        if (control.exists && control.get('status') !== 'ACTIVE') continue;
        await callback(doc.id);
      }
      cursor = page.docs.at(-1);
      if (page.size < 200) break;
    } while (cursor);
  }

  return {
    registerDeviceToken: onCall({region, enforceAppCheck: true}, async request => {
      if (!request.auth) throw new HttpsError('unauthenticated', 'Sign in first.');
      await assertActive(request.auth.uid);
      const token = request.data?.token;
      if (!validToken(token)) throw new HttpsError('invalid-argument', 'Invalid device token.');
      const user = await getAuth().getUser(request.auth.uid);
      if (user.disabled) throw new HttpsError('permission-denied', 'Account unavailable.');
      await tokens.doc(digest(token)).set({token, uid: request.auth.uid, collegeId: user.customClaims?.collegeId || '',
        updatedAt: FieldValue.serverTimestamp()});
      return {registered: true};
    }),
    unregisterDeviceToken: onCall({region, enforceAppCheck: true}, async request => {
      if (!request.auth) throw new HttpsError('unauthenticated', 'Sign in first.');
      const token = request.data?.token;
      if (!validToken(token)) throw new HttpsError('invalid-argument', 'Invalid device token.');
      const ref = tokens.doc(digest(token));
      const doc = await ref.get();
      if (doc.exists && doc.get('uid') === request.auth.uid) await ref.delete();
      return {unregistered: true};
    }),
    dispatchNotification: onDocumentCreated({document: 'notifications/{notificationId}', region}, async event => {
      const n = event.data?.data();
      if (!n || !n.userId || !n.collegeId) return;
      const dispatch = db.collection('notificationDispatch').doc(event.params.notificationId);
      const claimed = await db.runTransaction(async tx => {
        const old = await tx.get(dispatch);
        if (old.exists && (old.get('status') === 'DONE' || (old.get('status') === 'PROCESSING' && Date.now() - (old.get('startedAt')?.toMillis?.() || 0) < 120000))) return false;
        tx.set(dispatch, {status: 'PROCESSING', startedAt: FieldValue.serverTimestamp()});
        return true;
      });
      if (!claimed) return;
      try {
        const user = await getAuth().getUser(n.userId).catch(error => error.code === 'auth/user-not-found' ? null : Promise.reject(error));
        const member = n.type === 'MEMBERSHIP';
        const control = await controls.doc(n.userId).get();
        if (!user || user.disabled || (control.exists && control.get('status') !== 'ACTIVE') || (!member && user.customClaims?.collegeId !== n.collegeId)) {
          await dispatch.set({status: 'DONE', skipped: true, finishedAt: FieldValue.serverTimestamp()}, {merge: true}); return;
        }
        const docs = await tokens.where('uid', '==', n.userId).get();
        const owned = docs.docs.filter(d => d.get('token'));
        const result = await sendTokens(messaging, owned, String(n.title || '').slice(0, 120), String(n.message || '').slice(0, 500),
          {notificationId: event.params.notificationId, driveId: String(n.driveId || '')}, ref => ref.delete());
        if (result.failed) throw new Error('FCM delivery failed for one or more devices');
        await dispatch.set({status: 'DONE', delivered: result.delivered, finishedAt: FieldValue.serverTimestamp()}, {merge: true});
      } catch (error) {
        await dispatch.set({status: 'FAILED', errorCode: String(error.code || 'delivery-error').slice(0, 80), finishedAt: FieldValue.serverTimestamp()}, {merge: true});
        throw error;
      }
    }),
    notifyDriveChanges: onDocumentUpdated({document: 'placementDrives/{driveId}', region, timeoutSeconds: 540}, async event => {
      const before = event.data?.before.data(), after = event.data?.after.data();
      if (!before || !after || !after.collegeId) return;
      const driveId = event.params.driveId;
      if (before.status !== 'APPROVED' && after.status === 'APPROVED') {
        await collegeStudents(after.collegeId, uid => putNote(`drive-approved:${driveId}`, uid, after.collegeId,
          'New placement drive', `${after.companyName}: ${after.role}`, 'DRIVE', driveId));
      } else if (before.status === 'APPROVED' && ['CANCELLED', 'CLOSED'].includes(after.status)) {
        await collegeStudents(after.collegeId, uid => putNote(`drive-${after.status}:${driveId}`, uid, after.collegeId,
          `Placement drive ${after.status.toLowerCase()}`, `${after.companyName}: ${after.role}`, 'DRIVE', driveId));
      } else if (before.status === 'APPROVED' && after.status === 'APPROVED' && before.updatedAt?.toMillis?.() !== after.updatedAt?.toMillis?.()) {
        await collegeStudents(after.collegeId, uid => putNote(`drive-updated:${driveId}:${after.updatedAt?.toMillis?.() || ''}`, uid, after.collegeId,
          'Placement drive updated', `${after.companyName}: ${after.role}`, 'DRIVE', driveId));
      }
      if (before.status === 'PENDING' && ['APPROVED', 'REJECTED'].includes(after.status)) {
        await putNote(`drive-decision:${driveId}:${after.status}`, after.createdBy, after.collegeId,
          'Company review decision', `${after.companyName}: ${after.status.toLowerCase()}`, 'VERIFICATION', driveId);
      }
    }),
    notifyMembershipDecision: onDocumentUpdated({document: 'membershipRequests/{uid}', region}, async event => {
      const before = event.data?.before.data(), after = event.data?.after.data();
      if (!before || !after || !['APPROVED', 'REJECTED'].includes(after.status) || before.status === after.status) return;
      await putNote(`membership:${event.params.uid}:${after.status}`, event.params.uid, after.collegeId,
        'College membership decision', `Your membership request was ${after.status.toLowerCase()}.`, 'MEMBERSHIP');
    }),
    remindPlacementDeadlines: onSchedule({schedule: 'every day 09:00', timeZone: 'Asia/Kolkata', region, timeoutSeconds: 540}, async () => {
      const tomorrow = new Date(Date.now() + 86400000).toISOString().slice(0, 10);
      const drives = await db.collection('placementDrives').where('status', '==', 'APPROVED').where('deadline', '==', tomorrow).get();
      for (const drive of drives.docs) {
        const d = drive.data();
        if (!d.collegeId || d.verified !== true) continue;
        await collegeStudents(d.collegeId, uid => putNote(`deadline:${drive.id}:${tomorrow}`, uid, d.collegeId,
          'Placement deadline tomorrow', `${d.companyName}: ${d.role}`, 'DEADLINE', drive.id));
      }
    })
  };
};

module.exports._test = {digest, validToken, invalidCode, retryableCode, sendTokens};
