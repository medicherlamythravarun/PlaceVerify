const {id, norm, groundedItems} = require('./research');
const SCHEMA_VERSION=2;
const categories=['quantitative','logical','verbal','mcq','coding','technical','hr','roadmap'];
const practiceSchema={type:'OBJECT',properties:{skills:{type:'ARRAY',items:{type:'STRING'}}},required:['skills',...categories]};
for(const category of categories) {
  const properties={text:{type:'STRING'},answer:{type:'STRING'}}; const required=['text','answer'];
  if(category==='technical') {properties.followUp={type:'STRING'};required.push('followUp');}
  if(category==='coding') for(const field of ['sampleInput','sampleOutput','approach','timeComplexity','spaceComplexity']) {properties[field]={type:'STRING'};required.push(field);}
  practiceSchema.properties[category]={type:'ARRAY',items:{type:'OBJECT',properties,required}};
}
function validateInput(data) {
  if(!data || typeof data!=='object' || Array.isArray(data)) throw Error('Invalid research request.');
  const allowed=['placementDriveId','focus','refresh'];
  if(Object.keys(data).some(k=>!allowed.includes(k))) throw Error('Only a published placement drive can be researched.');
  if(typeof data.placementDriveId!=='string' || !/^[A-Za-z0-9_-]{1,128}$/.test(data.placementDriveId)) throw Error('Invalid placement drive.');
  const focus=data.focus || 'All'; if(!['All','Online Assessment','Technical','HR'].includes(focus)) throw Error('Invalid focus.');
  if(data.refresh!==undefined && typeof data.refresh!=='boolean') throw Error('Invalid refresh option.');
  return {placementDriveId:data.placementDriveId,focus};
}
function trustedInput(driveId,drive,focus) {
  return {placementDriveId:driveId,company:drive.companyName,role:drive.role,package:drive.package || '',description:drive.details || '',skills:drive.skills || '',companyWebsite:drive.companyWebsite || '',registryIdentifier:drive.registryIdentifier || '',registryRecordId:drive.registryRecordId || '',recruitmentDate:drive.recruitmentDate || '',deadline:drive.deadline || '',hiringType:'On-Campus',experience:'Fresher',focus};
}
function cacheId(uid,input) {return id(JSON.stringify([SCHEMA_VERSION,uid,input]));}
function reportedDate(text) {
  const m=text.match(/\breported (?:on|date)\s*:?\s*(\d{4}-\d{2}-\d{2})\b/i); if(!m) return '';
  const d=new Date(m[1]+'T00:00:00.000Z'); return Number.isFinite(d.getTime()) && d.getTime()<=Date.now() && d.toISOString().slice(0,10)===m[1]?m[1]:'';
}
function safeSource(link) {
  try {const u=new URL(link); return u.protocol==='https:' && !u.username && !u.password && !u.port && !/^(localhost|\d+\.\d+\.\d+\.\d+)$/i.test(u.hostname) && u.hostname.includes('.') && link.length<=2000;} catch {return false;}
}
function sourceClass(link, companyWebsite) {
  if(!safeSource(link) || !safeSource(companyWebsite)) return 'PUBLIC_REPORT';
  const source=new URL(link).hostname.toLowerCase(), company=new URL(companyWebsite).hostname.toLowerCase();
  // A drive-supplied company website is not independent proof of ownership.
  return source===company || source.endsWith(`.${company}`) ? 'COMPANY_DOMAIN_MATCH' : 'PUBLIC_REPORT';
}
function explicitInstitution(text) {
  const match=text.match(/\b(?:at|from)\s+([A-Z][A-Za-z0-9&.' -]{2,100}\s+(?:University|College|Institute))\b/);
  return match ? match[1].trim() : '';
}
function parseReport(candidate, raw, input) {
  let data; try {data=JSON.parse(String(raw||'').replace(/^\s*```(?:json)?\s*/i,'').replace(/\s*```\s*$/,''));} catch (_) {throw Error('Malformed structured report.');}
  if(!data || typeof data!=='object' || Array.isArray(data) || !Array.isArray(data.skills) || data.skills.some(x=>typeof x!=='string')) throw Error('Invalid report overview.');
  const sections={};
  for(const section of categories) {
    if(!Array.isArray(data[section]) || !data[section].length || (section==='roadmap' && data[section].length!==7)) throw Error(`Missing ${section} section.`);
    sections[section]=data[section].slice(0,20).map(x=>{
      if(!x || typeof x!=='object' || Array.isArray(x) || typeof x.text!=='string' || !x.text.trim() || typeof x.answer!=='string' || !x.answer.trim()) throw Error(`Invalid ${section} item.`);
      for(const field of ['followUp','sampleInput','sampleOutput','approach','timeComplexity','spaceComplexity']) if(x[field]!==undefined && typeof x[field]!=='string') throw Error('Invalid item field.');
      if(section==='coding' && ['sampleInput','sampleOutput','approach','timeComplexity','spaceComplexity'].some(k=>typeof x[k]!=='string' || !x[k].trim())) throw Error('Incomplete coding item.');
      if(section==='technical' && (typeof x.followUp!=='string' || !x.followUp.trim())) throw Error('Incomplete technical item.');
      return {text:x.text.trim().slice(0,1500),answer:x.answer.slice(0,3000),followUp:(x.followUp||'').slice(0,1000),sampleInput:(x.sampleInput||'').slice(0,500),sampleOutput:(x.sampleOutput||'').slice(0,500),approach:(x.approach||'').slice(0,1500),timeComplexity:(x.timeComplexity||'').slice(0,300),spaceComplexity:(x.spaceComplexity||'').slice(0,300),origin:'AI-generated practice question'};
    });
  }
  // Grounding supports establish a source association, not truth. Require explicit on-campus wording and subject in each complete supported item.
  const sourced=groundedItems(candidate || {},'',input.role).filter(x=>safeSource(x.sourceUrl) && !/\b(?:off[ -]campus|walk[ -]in|lateral|experienced hire)\b/i.test(x.text) && /\b(?:on[ -]campus|campus placement|campus recruitment|university recruitment)\b/i.test(x.text) && norm(x.text).includes(norm(input.company)) && norm(x.text).includes(norm(input.role))).map(x=>{
    const evidenceType=sourceClass(x.sourceUrl,input.companyWebsite);
    return {text:x.text,category:x.kind==='EXPERIENCE'?'Candidate experience':x.kind==='ROUND'?'Campus selection round':'Reported question',answer:'',origin:evidenceType==='COMPANY_DOMAIN_MATCH'?'Company website listed on drive (ownership unverified)':x.kind==='EXPERIENCE'?'Publicly reported campus interview experience':x.kind==='ROUND'?'Publicly reported campus selection round':'Publicly reported campus interview question',evidenceType,sourceUrl:x.sourceUrl,sourceTitle:x.sourceTitle,date:reportedDate(x.text),institution:explicitInstitution(x.text)};
  });
  return {schemaVersion:SCHEMA_VERSION,overview:{company:input.company,role:input.role,package:input.package,description:input.description,skills:data.skills.slice(0,30).map(x=>x.slice(0,200)),hiringType:'On-Campus'},rounds:sourced.filter(x=>x.category==='Campus selection round'),experiences:sourced.filter(x=>x.category==='Candidate experience'),recentQuestions:sourced.filter(x=>x.category==='Reported question' && x.date && Date.now()-Date.parse(x.date)>=0 && Date.now()-Date.parse(x.date)<=365*86400000),sourced,sections,practice:categories.flatMap(key=>sections[key].map(x=>({...x,category:key}))),evidenceMessage:sourced.length?'Public candidate reports are unverified.':'No reliable on-campus interview experiences were found for this company and role.'};
}
module.exports={SCHEMA_VERSION,validateInput,trustedInput,cacheId,parseReport,practiceSchema,safeSource,sourceClass,explicitInstitution};
