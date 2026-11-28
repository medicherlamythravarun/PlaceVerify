const {initializeTestEnvironment, assertFails, assertSucceeds} = require('@firebase/rules-unit-testing');
const {doc, setDoc, getDoc, deleteDoc, updateDoc, collection, getDocs, query, where, Timestamp} = require('firebase/firestore');
const fs = require('node:fs');
const test = require('node:test');
const assert = require('node:assert/strict');
let env;
test.before(async () => {
  env = await initializeTestEnvironment({projectId:'demo-placeverify',firestore:{rules:fs.readFileSync('../firestore.rules','utf8')}});
  await env.withSecurityRulesDisabled(async context => {
    const db = context.firestore();
    for (const path of ['users/new-student','applications/app','misinformationReports/r']) await deleteDoc(doc(db,path));
    await setDoc(doc(db,'companies/a'),{collegeId:'a',approved:true,name:'Company'});
    await setDoc(doc(db,'companies/b'),{collegeId:'b',approved:true,name:'Other'});
    await setDoc(doc(db,'preparationKits/k'),{collegeId:'a'});
    await setDoc(doc(db,'preparationKits/k/interviewQuestions/q'),{text:'Question'});
  });
});
test.after(async () => { if (env) await env.cleanup(); });
test('college access and trusted writes', async () => {
  const a = env.authenticatedContext('alice',{collegeId:'a',role:'STUDENT'}).firestore();
  const b = env.authenticatedContext('bob',{collegeId:'b',role:'STUDENT'}).firestore();
  const unauth = env.unauthenticatedContext().firestore();
  await assertSucceeds(getDoc(doc(a,'companies/a')));
  await assertFails(getDoc(doc(b,'companies/a')));
  await assertFails(getDoc(doc(unauth,'companies/a')));
  await assertFails(setDoc(doc(a,'companies/new'),{collegeId:'a',approved:true}));
  await assertFails(setDoc(doc(a,'preparationKits/k/interviewQuestions/fake'),{text:'fake'}));
  await assertSucceeds(getDoc(doc(a,'preparationKits/k/interviewQuestions/q')));
  await assertFails(getDoc(doc(b,'preparationKits/k/interviewQuestions/q')));
});
test('progress is private to its owner', async () => {
  const a = env.authenticatedContext('alice',{collegeId:'a'}).firestore();
  const b = env.authenticatedContext('bob',{collegeId:'a'}).firestore();
  const progress = doc(a,'studentPreparationProgress/alice/questions/q');
  await assertSucceeds(setDoc(progress,{bookmarked:true,completed:false,updatedAt:Timestamp.now()}));
  await assertFails(getDoc(doc(b,'studentPreparationProgress/alice/questions/q')));
  await assertFails(setDoc(doc(b,'studentPreparationProgress/alice/questions/q'),{bookmarked:true,completed:true,updatedAt:Timestamp.now()}));
});

test('student profile creation is restricted to its authenticated owner and student fields', async () => {
  const a = env.authenticatedContext('new-student',{email:'alice@example.test'}).firestore();
  const b = env.authenticatedContext('other',{email:'other@example.test'}).firestore();
  const anon = env.unauthenticatedContext().firestore();
  const ref = doc(a,'users/new-student');
  const valid = {uid:'new-student',name:'Alice',email:'alice@example.test',role:'STUDENT',institution:'College',createdAt:1};
  await assertFails(setDoc(ref,{...valid,role:'SUPER_ADMIN'}));
  await assertFails(setDoc(ref,{...valid,role:'PLACEMENT_OFFICER'}));
  await assertFails(setDoc(ref,{...valid,collegeId:'trusted-college'}));
  await assertFails(setDoc(ref,{...valid,uid:'other'}));
  await assertFails(setDoc(ref,{...valid,email:'other@example.test'}));
  await assertFails(setDoc(doc(b,'users/new-student'),valid));
  await assertFails(setDoc(doc(anon,'users/new-student'),valid));
  await assertSucceeds(setDoc(ref,valid));
  await assertSucceeds(getDoc(ref));
  await assertFails(getDoc(doc(b,'users/new-student')));
  await assertFails(setDoc(ref,{...valid,role:'SUPER_ADMIN'}));
  await assertFails(setDoc(ref,{...valid,createdAt:2}));
  assert.equal((await getDoc(ref)).data().role,'STUDENT');
});
test('privileged claims cannot self-register a student profile', async () => {
  const officer = env.authenticatedContext('officer',{email:'officer@example.test',role:'PLACEMENT_OFFICER'}).firestore();
  await assertFails(setDoc(doc(officer,'users/officer'),{uid:'officer',name:'Officer',email:'officer@example.test',role:'STUDENT',institution:'College',createdAt:1}));
});

test('college reads, queries, and verified records', async () => {
  await env.withSecurityRulesDisabled(async c => {const db=c.firestore();
    await setDoc(doc(db,'opportunities/a'),{collegeId:'a',isVerified:true,title:'Verified'});
    await setDoc(doc(db,'opportunities/b'),{collegeId:'b',isVerified:true,title:'Other'});
    await setDoc(doc(db,'opportunities/draft'),{collegeId:'a',isVerified:false});
    await setDoc(doc(db,'placementDrives/drive'),{collegeId:'a',verified:true});
    await setDoc(doc(db,'researchJobs/job'),{collegeId:'a',requestedBy:'alice'});
    await setDoc(doc(db,'preparationKits/k/interviewExperiences/e'),{text:'Experience'});
    await setDoc(doc(db,'researchProviderState/gemini'),{retryAt:Timestamp.now()});
  });
  const a=env.authenticatedContext('alice',{collegeId:'a',role:'STUDENT'}).firestore();
  const b=env.authenticatedContext('bob',{collegeId:'b',role:'STUDENT'}).firestore();
  const officer=env.authenticatedContext('officer',{collegeId:'a',role:'PLACEMENT_OFFICER'}).firestore();
  const admin=env.authenticatedContext('admin',{collegeId:'a',role:'SUPER_ADMIN'}).firestore();
  await assertSucceeds(getDocs(query(collection(a,'opportunities'),where('collegeId','==','a'),where('isVerified','==',true))));
  await assertFails(getDocs(collection(a,'opportunities')));
  await assertFails(getDoc(doc(a,'opportunities/b')));
  await assertFails(getDoc(doc(a,'opportunities/draft')));
  await assertSucceeds(getDoc(doc(officer,'opportunities/draft')));
  await assertSucceeds(getDoc(doc(admin,'placementDrives/drive')));
  await assertFails(setDoc(doc(officer,'opportunities/a'),{collegeId:'a',isVerified:true,title:'Forged'}));
  await assertFails(updateDoc(doc(admin,'opportunities/a'),{title:'Altered'}));
  await assertFails(setDoc(doc(officer,'companies/new'),{collegeId:'a',approved:true}));
  await assertSucceeds(getDoc(doc(a,'researchJobs/job')));
  await assertFails(getDoc(doc(b,'researchJobs/job')));
  await assertSucceeds(getDoc(doc(a,'preparationKits/k/interviewExperiences/e')));
  await assertFails(getDoc(doc(b,'preparationKits/k/interviewExperiences/e')));
  await assertFails(getDoc(doc(a,'researchProviderState/gemini')));
  await assertFails(setDoc(doc(a,'researchJobs/new'),{collegeId:'a'}));
  await assertSucceeds(getDoc(doc(a,'preparationKits/not-yet-created')));
});

test('personal records and staff actions use owner, role and college', async () => {
  const a=env.authenticatedContext('alice',{collegeId:'a',role:'STUDENT'}).firestore();
  const b=env.authenticatedContext('bob',{collegeId:'a',role:'STUDENT'}).firestore();
  const officer=env.authenticatedContext('officer',{collegeId:'a',role:'PLACEMENT_OFFICER'}).firestore();
  const admin=env.authenticatedContext('admin',{collegeId:'a',role:'SUPER_ADMIN'}).firestore();
  const otherAdmin=env.authenticatedContext('other-admin',{collegeId:'b',role:'SUPER_ADMIN'}).firestore();
  await env.withSecurityRulesDisabled(async c=> {const db=c.firestore();
    await setDoc(doc(db,'notifications/n'),{userId:'alice',collegeId:'a',isRead:false});
    await setDoc(doc(db,'verificationRequests/v'),{collegeId:'a',status:'Pending'});
  });
  await assertSucceeds(setDoc(doc(a,'users/alice/savedPlacements/a'),{savedAt:Timestamp.now()}));
  await assertFails(setDoc(doc(a,'users/alice/savedPlacements/b'),{savedAt:Timestamp.now()}));
  await assertFails(getDoc(doc(b,'users/alice/savedPlacements/a')));
  await assertSucceeds(getDoc(doc(a,'notifications/n')));
  await assertFails(getDoc(doc(b,'notifications/n')));
  await assertSucceeds(updateDoc(doc(a,'notifications/n'),{isRead:true}));
  await assertFails(updateDoc(doc(a,'notifications/n'),{userId:'bob'}));
  const application={userId:'alice',collegeId:'a',opportunityId:'a',opportunityTitle:'Role',companyName:'Company',appliedDate:'today',status:'Applied',ctc:''};
  await assertSucceeds(setDoc(doc(a,'applications/app'),application));
  await assertFails(setDoc(doc(b,'applications/fake'),application));
  await assertFails(setDoc(doc(a,'applications/other'),{...application,opportunityId:'b'}));
  await assertSucceeds(getDoc(doc(officer,'applications/app')));
  await assertFails(getDoc(doc(otherAdmin,'applications/app')));
  const report={collegeId:'a',title:'Suspicious',companyName:'Company',reportedBy:'alice',reason:'Reason',status:'Pending',date:'today'};
  await assertSucceeds(setDoc(doc(a,'misinformationReports/r'),report));
  await assertFails(setDoc(doc(b,'misinformationReports/fake'),report));
  await assertFails(updateDoc(doc(a,'misinformationReports/r'),{status:'Resolved'}));
  await assertSucceeds(updateDoc(doc(officer,'misinformationReports/r'),{status:'Investigating'}));
  await assertFails(updateDoc(doc(officer,'verificationRequests/v'),{status:'Approved'}));
  await assertFails(updateDoc(doc(otherAdmin,'verificationRequests/v'),{status:'Approved'}));
  await assertFails(updateDoc(doc(admin,'verificationRequests/v'),{status:'Approved'}));
  await assertFails(setDoc(doc(a,'unknownCollection/x'),{value:true}));
});

test('profile edits cannot change identity or role', async () => {
  const a=env.authenticatedContext('new-student',{email:'alice@example.test'}).firestore();
  await assertSucceeds(updateDoc(doc(a,'users/new-student'),{name:'New Name'}));
  await assertFails(updateDoc(doc(a,'users/new-student'),{role:'SUPER_ADMIN'}));
  await assertFails(updateDoc(doc(a,'users/new-student'),{collegeId:'a'}));
});

test('no college claim means no college data or provider state access', async () => {
  const user=env.authenticatedContext('no-college',{email:'n@example.test'}).firestore();
  const anonymous=env.unauthenticatedContext().firestore();
  await assertFails(getDoc(doc(user,'opportunities/a')));
  await assertFails(getDoc(doc(user,'companies/a')));
  await assertFails(getDoc(doc(user,'preparationKits/k')));
  await assertFails(getDoc(doc(anonymous,'preparationKits/k')));
  await assertFails(getDoc(doc(user,'researchRateLimits/no-college')));
});

test('approved visibility is college scoped and pending or rejected drives stay hidden', async () => {
  await env.withSecurityRulesDisabled(async context => {
    const db = context.firestore();
    await setDoc(doc(db, 'opportunities/approved-test'), {collegeId:'a',isVerified:true,approvalStatus:'APPROVED',legalVerificationStatus:'UNAVAILABLE'});
    await setDoc(doc(db, 'opportunities/pending-test'), {collegeId:'a',isVerified:false,approvalStatus:'PENDING'});
    await setDoc(doc(db, 'opportunities/rejected-test'), {collegeId:'a',isVerified:false,approvalStatus:'REJECTED'});
    await setDoc(doc(db, 'placementDrives/pending-test'), {collegeId:'a',verified:false,status:'PENDING'});
    await setDoc(doc(db, 'placementDrives/rejected-test'), {collegeId:'a',verified:false,status:'REJECTED'});
  });
  const student = env.authenticatedContext('student-visibility',{collegeId:'a',role:'STUDENT'}).firestore();
  const other = env.authenticatedContext('other-visibility',{collegeId:'b',role:'STUDENT'}).firestore();
  const invalid = env.authenticatedContext('invalid-role',{collegeId:'a',role:'ADMIN'}).firestore();
  await assertSucceeds(getDoc(doc(student,'opportunities/approved-test')));
  await assertFails(getDoc(doc(other,'opportunities/approved-test')));
  for (const id of ['pending-test','rejected-test']) {
    await assertFails(getDoc(doc(student,`opportunities/${id}`)));
    await assertFails(getDoc(doc(student,`placementDrives/${id}`)));
    await assertFails(getDoc(doc(invalid,`placementDrives/${id}`)));
  }
});

test('registry cache and registration writes are backend-only and reads are scoped', async () => {
 await env.withSecurityRulesDisabled(async context => { const db=context.firestore();
   await setDoc(doc(db,'companyRegistry/ABC-1234'),{legalName:'Synthetic fixture'});
   await setDoc(doc(db,'placementRegistrations/test-registration'),{collegeId:'a',userId:'alice',status:'Registered'});
   await setDoc(doc(db,'companyVerificationHistory/test-history'),{collegeId:'a',userId:'alice',query:'fixture'});
 });
 const a=env.authenticatedContext('alice',{collegeId:'a',role:'STUDENT'}).firestore();
 const other=env.authenticatedContext('bob',{collegeId:'b',role:'STUDENT'}).firestore();
 const peer=env.authenticatedContext('peer',{collegeId:'a',role:'STUDENT'}).firestore();
 const staff=env.authenticatedContext('officer',{collegeId:'a',role:'PLACEMENT_OFFICER'}).firestore();
 await assertFails(getDoc(doc(a,'companyRegistry/ABC-1234')));
 await assertFails(setDoc(doc(staff,'companyRegistry/ABC-1234'),{legalName:'Fake'}));
 await assertSucceeds(getDoc(doc(a,'placementRegistrations/test-registration')));
 await assertSucceeds(getDoc(doc(staff,'placementRegistrations/test-registration')));
 await assertFails(getDoc(doc(peer,'placementRegistrations/test-registration')));
 await assertFails(getDoc(doc(other,'placementRegistrations/test-registration')));
 await assertFails(updateDoc(doc(a,'placementRegistrations/test-registration'),{status:'Selected'}));
 await assertSucceeds(getDoc(doc(a,'companyVerificationHistory/test-history')));
 await assertFails(getDoc(doc(peer,'companyVerificationHistory/test-history')));
});

test('membership requests are private or college-admin scoped and server managed', async () => {
 await env.withSecurityRulesDisabled(async c => { await setDoc(doc(c.firestore(),'membershipRequests/member-a'),{uid:'member-a',collegeId:'a',status:'PENDING'}); await setDoc(doc(c.firestore(),'colleges/a'),{name:'Fixture',active:true}); });
 const member=env.authenticatedContext('member-a',{}).firestore();
 const admin=env.authenticatedContext('admin-a',{collegeId:'a',role:'SUPER_ADMIN'}).firestore();
 const other=env.authenticatedContext('admin-b',{collegeId:'b',role:'SUPER_ADMIN'}).firestore();
 const peer=env.authenticatedContext('peer',{collegeId:'a',role:'STUDENT'}).firestore();
 await assertSucceeds(getDoc(doc(member,'colleges/a')));
 await assertSucceeds(getDoc(doc(member,'membershipRequests/member-a')));
 await assertSucceeds(getDoc(doc(admin,'membershipRequests/member-a')));
 await assertFails(getDoc(doc(other,'membershipRequests/member-a')));
 await assertFails(getDoc(doc(peer,'membershipRequests/member-a')));
 await assertFails(updateDoc(doc(member,'membershipRequests/member-a'),{status:'APPROVED'}));
});

test('suspension blocks existing tokens from direct Firestore access', async () => {
 await env.withSecurityRulesDisabled(async c => { const db=c.firestore(); await setDoc(doc(db,'accountControls/suspended'),{uid:'suspended',collegeId:'a',status:'SUSPENDED'}); await setDoc(doc(db,'opportunities/suspended-test'),{collegeId:'a',isVerified:true}); });
 const blocked=env.authenticatedContext('suspended',{collegeId:'a',role:'STUDENT'}).firestore();
 const admin=env.authenticatedContext('admin-status',{collegeId:'a',role:'SUPER_ADMIN'}).firestore();
 await assertFails(getDoc(doc(blocked,'opportunities/suspended-test')));
 await assertFails(updateDoc(doc(blocked,'accountControls/suspended'),{status:'ACTIVE'}));
 await assertSucceeds(getDoc(doc(admin,'accountControls/suspended')));
});

test('interview reports are private, college scoped, and server written', async () => {
 await env.withSecurityRulesDisabled(async context => { await setDoc(doc(context.firestore(),'users/alice/interviewReports/private'),{uid:'alice',collegeId:'a',status:'READY',input:{description:'Private'}}); });
 const alice=env.authenticatedContext('alice',{collegeId:'a',role:'STUDENT'}).firestore();
 const bob=env.authenticatedContext('bob',{collegeId:'a',role:'STUDENT'}).firestore();
 const moved=env.authenticatedContext('alice',{collegeId:'b',role:'STUDENT'}).firestore();
 await assertSucceeds(getDoc(doc(alice,'users/alice/interviewReports/private')));
 await assertFails(getDoc(doc(bob,'users/alice/interviewReports/private')));
 await assertFails(getDoc(doc(moved,'users/alice/interviewReports/private')));
 await assertFails(setDoc(doc(alice,'users/alice/interviewReports/forged'),{uid:'alice',collegeId:'a'}));
});

test('private resume versions are readable only by their owner and never client-writable',async()=>{
  await env.withSecurityRulesDisabled(async context=>{await setDoc(doc(context.firestore(),'users/alice/resumeVersions/test'),{collegeId:'a',originalText:'private'});});
  const alice=env.authenticatedContext('alice',{collegeId:'a',role:'STUDENT'}).firestore();
  const peer=env.authenticatedContext('peer',{collegeId:'a',role:'STUDENT'}).firestore();
  const officer=env.authenticatedContext('officer',{collegeId:'a',role:'PLACEMENT_OFFICER'}).firestore();
  const other=env.authenticatedContext('alice',{collegeId:'b',role:'STUDENT'}).firestore();
  await assertSucceeds(getDoc(doc(alice,'users/alice/resumeVersions/test')));
  await assertFails(getDoc(doc(peer,'users/alice/resumeVersions/test')));
  await assertFails(getDoc(doc(officer,'users/alice/resumeVersions/test')));
  await assertFails(getDoc(doc(other,'users/alice/resumeVersions/test')));
  await assertFails(setDoc(doc(alice,'users/alice/resumeVersions/new'),{collegeId:'a',originalText:'forged'}));
  await assertFails(deleteDoc(doc(alice,'users/alice/resumeVersions/test')));
});
