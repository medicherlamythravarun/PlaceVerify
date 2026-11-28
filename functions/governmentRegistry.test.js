const test=require('node:test'); const assert=require('node:assert/strict'); const {lookupGovernment}=require('./governmentRegistry');
const fixture={CIN:'U12345MH2020PTC123456',CompanyName:'SYNTHETIC EXAMPLE PRIVATE LIMITED',CompanyStatus:'Active'};
test('accepts only exact CIN or legal name and preserves source metadata',async()=>{
 const fetchImpl=async()=>({ok:true,json:async()=>({status:'ok',updated_date:'2026-10-13',records:[fixture]})});
 const r=await lookupGovernment({mode:'identifier',query:fixture.CIN,apiKey:'test-only',fetchImpl}); assert.equal(r.records[0].source,'DATA_GOV_MCA'); assert.equal(r.records[0].resourceUpdatedAt,'2026-10-13');
 assert.equal((await lookupGovernment({mode:'name',query:'OTHER COMPANY',apiKey:'test-only',fetchImpl})).records.length,0);
});
test('rejects mismatches, malformed responses and service errors without exposing secrets',async()=>{
 const bad=async()=>({ok:true,json:async()=>({records:[{CIN:123}]})});
 await assert.rejects(lookupGovernment({mode:'identifier',query:fixture.CIN,apiKey:'test-secret',fetchImpl:bad}),e=>e.code==='MALFORMED'&&!e.message.includes('test-secret'));
 for(const status of [400,401,403,429,500]) await assert.rejects(lookupGovernment({mode:'identifier',query:fixture.CIN,apiKey:'test-secret',fetchImpl:async()=>({ok:false,status})}),e=>!e.message.includes('test-secret'));
});
