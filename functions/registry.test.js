const test = require('node:test');
const assert = require('node:assert/strict');
const {normalizeId, validIdentifier, normalizeName, officialUrl} = require('./registry');
test('registry identifiers and names are normalized and validated', () => {
 assert.equal(normalizeId(' l12345mh2020ptc123456 '), 'L12345MH2020PTC123456');
 assert.equal(validIdentifier('U12345MH2020PTC123456'), true);
 assert.equal(validIdentifier('ABC-1234'), true);
 assert.equal(validIdentifier('ABC1234'), false);
 assert.equal(validIdentifier('../ABC-1234'), false);
 assert.equal(normalizeName(' Example   Limited '), 'example limited');
});
test('only official HTTPS source hosts are accepted', () => {
 assert.equal(officialUrl('https://data.gov.in/catalog/company-master-data'), true);
 assert.equal(officialUrl('https://www.mca.gov.in/'), true);
 assert.equal(officialUrl('https://mca.gov.in.evil.test/'), false);
 assert.equal(officialUrl('http://data.gov.in/'), false);
});
