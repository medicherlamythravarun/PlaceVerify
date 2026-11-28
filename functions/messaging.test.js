const test = require('node:test');
const assert = require('node:assert/strict');
const {digest, validToken, invalidCode, sendTokens} = require('./messaging')._test;

test('device tokens are validated and keyed without exposing the token in document IDs', () => {
  assert.equal(validToken('a'.repeat(40)), true);
  assert.equal(validToken('a b'.repeat(20)), false);
  assert.equal(validToken('short'), false);
  assert.equal(digest('private-token').length, 64);
  assert.equal(digest('private-token').includes('private-token'), false);
});

test('mocked FCM delivery cleans invalid tokens and counts valid devices', async () => {
  const removed = [];
  const docs = [0, 1, 2].map(i => ({data: () => ({token: `token-${i}`}), ref: {delete: async () => removed.push(i)}}));
  let calls = 0;
  const messaging = {sendEachForMulticast: async request => {
    calls++;
    assert.equal(request.android.notification.channelId, 'placement_updates');
    assert.equal(request.data.route, 'notifications');
    return {responses: request.tokens.map((_,i) => calls===1 ?
      [{success: true}, {success: false, error: {code: 'messaging/registration-token-not-registered'}},
        {success: false, error: {code: 'messaging/quota-exceeded'}}][i] : {success: false, error: {code: 'messaging/quota-exceeded'}})};
  }};
  const result = await sendTokens(messaging, docs, 'Title', 'Body', {}, ref => ref.delete());
  assert.deepEqual(result, {delivered: 1, failed: 1});
  assert.deepEqual(removed, [1]);
  assert.equal(calls, 3);
  assert.equal(invalidCode('messaging/quota-exceeded'), false);
});

test('FCM provider retries are bounded', async () => {
  let calls = 0;
  const messaging = {sendEachForMulticast: async () => { calls++; const error = new Error('unavailable'); error.code = 'messaging/server-unavailable'; throw error; }};
  await assert.rejects(sendTokens(messaging, [{data: () => ({token: 'x'})}], 'T', 'B', {}, async () => {}));
  assert.equal(calls, 3);
});
