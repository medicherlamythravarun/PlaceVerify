const CIN = /^[LU][0-9]{5}[A-Z]{2}[0-9]{4}[A-Z]{3}[0-9]{6}$/;
const LLPIN = /^[A-Z]{3}-[0-9]{4}$/;
function normalizeId(input) { return String(input || '').trim().toUpperCase(); }
function validIdentifier(input) { const id = normalizeId(input); return CIN.test(id) || LLPIN.test(id); }
function normalizeName(input) { return String(input || '').normalize('NFKC').trim().toLowerCase().replace(/\s+/g, ' '); }
function officialUrl(input) {
  try { const u = new URL(input); return u.protocol === 'https:' && !u.username && !u.password && ['mca.gov.in','data.gov.in'].some(h => u.hostname === h || u.hostname.endsWith('.' + h)); } catch { return false; }
}
module.exports = {normalizeId, validIdentifier, normalizeName, officialUrl};
