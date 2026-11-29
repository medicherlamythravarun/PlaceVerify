const { normalizeId, normalizeName } = require('./registry');
const ENDPOINT='https://api.data.gov.in/resource/4dbe5667-7b6b-41d7-82af-211562424d9a';
const CIN=/^[LU][0-9]{5}[A-Z]{2}[0-9]{4}[A-Z]{3}[0-9]{6}$/;
class GovernmentError extends Error { constructor(code) { super('Government registry request unavailable'); this.code=code; } }

function validateQuery(mode, query) {
 if (typeof query !== 'string' || query.length > 200) throw new GovernmentError('INVALID_ARGUMENT');
 if (mode==='identifier') { const cin=normalizeId(query); if (!CIN.test(cin)) throw new GovernmentError('INVALID_ARGUMENT'); return cin; }
 if (mode==='name') { const name=query.normalize('NFKC').trim().replace(/\s+/g,' '); if (name.length<3 || !/[\p{L}\p{N}]/u.test(name)) throw new GovernmentError('INVALID_ARGUMENT'); return name; }
 throw new GovernmentError('INVALID_ARGUMENT');
}

function clean(value, max=1000) { return typeof value==='string' ? value.trim().slice(0,max) : ''; }

function matchesQuery(mode, legalName, identifier, query) {
 if (mode === 'identifier') {
  return identifier === query;
 }
 const normLegal = normalizeName(legalName);
 const normQuery = normalizeName(query);
 if (normLegal === normQuery) return true;
 if (normQuery.length >= 3 && (normLegal.includes(normQuery) || normQuery.includes(normLegal))) return true;
 const queryTokens = normQuery.split(/\s+/).filter(w => w.length >= 3);
 if (queryTokens.length > 0 && queryTokens.every(w => normLegal.includes(w))) return true;
 return false;
}

function normalizeResponse(body, mode, query, now=new Date()) {
 if (!body || typeof body!=='object' || !Array.isArray(body.records) || (body.status && body.status !== 'ok')) throw new GovernmentError('MALFORMED');
 const records=[]; const seen=new Set();
 for (const item of body.records) {
  if (!item || typeof item!=='object' || typeof item.CIN!=='string' || typeof item.CompanyName!=='string') throw new GovernmentError('MALFORMED');
  const identifier=normalizeId(item.CIN), legalName=clean(item.CompanyName,200);
  if (!CIN.test(identifier) || !legalName) throw new GovernmentError('MALFORMED');
  if (!matchesQuery(mode, legalName, identifier, query)) continue;
  if (seen.has(identifier)) continue; seen.add(identifier);
  records.push({
   identifier,
   legalName,
   normalizedName:normalizeName(legalName),
   registrationStatus:clean(item.CompanyStatus,100),
   incorporationDate:clean(item.CompanyRegistrationdate_date,100),
   registeredState:clean(item.CompanyStateCode,100),
   registeredOfficeAddress:clean(item.Registered_Office_Address,1000),
   registrar:clean(item.CompanyROCcode,100),
   companyCategory:clean(item.CompanyCategory,200),
   companyClass:clean(item.CompanyClass,100),
   sourceUrl:'https://data.gov.in/catalog/company-master-data',
   source:'DATA_GOV_MCA',
   evidenceType:'GOVERNMENT_API',
   resourceUpdatedAt:clean(body.updated_date,100),
   retrievedAt:now.toISOString()
  });
 }
 return records;
}

async function lookupGovernment({mode,query,apiKey,fetchImpl=fetch,timeoutMs=10000}) {
 const normalized=validateQuery(mode,query); if (!apiKey) throw new GovernmentError('CONFIGURATION');
 const url=new URL(ENDPOINT); url.searchParams.set('api-key',apiKey); url.searchParams.set('format','json'); url.searchParams.set('offset','0'); url.searchParams.set('limit','20'); url.searchParams.set(mode==='identifier'?'filters[CIN]':'filters[CompanyName]',normalized);
 let response;
 for (let attempt=0;attempt<2;attempt++) {
  try { response=await fetchImpl(url.toString(),{signal:AbortSignal.timeout(timeoutMs)}); }
  catch { if (attempt===0) continue; throw new GovernmentError('NETWORK'); }
  if (response.ok) break;
  if (response.status>=500 && attempt===0) continue;
  throw new GovernmentError(response.status===429?'QUOTA':response.status===401||response.status===403?'AUTH':response.status===400?'BAD_REQUEST':'UNAVAILABLE');
 }

 let body; try { body=await response.json(); } catch { throw new GovernmentError('MALFORMED'); }
 return {records:normalizeResponse(body,mode,normalized), query:normalized};
}

module.exports={CIN,GovernmentError,validateQuery,normalizeResponse,lookupGovernment};
