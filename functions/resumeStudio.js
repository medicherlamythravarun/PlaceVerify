const {Document, Packer, Paragraph, TextRun, HeadingLevel} = require('docx');
const PDFDocument = require('pdfkit');

const MAX_TEXT=30000, MAX_FILE=2*1024*1024;
const headings=['Personal Information','Professional Summary','Education','Technical Skills','Projects','Internships','Work Experience','Certifications','Achievements','Relevant Links'];
const skillTerms=['javascript','typescript','java','kotlin','python','c++','c#','sql','mysql','postgresql','mongodb','firebase','android','jetpack compose','react','node.js','html','css','git','docker','aws','azure','machine learning','data structures','algorithms','rest api','spring boot','flutter','excel','communication','testing'];
const stop=new Set('about above after again against all also and any are because been before being below between both but can could did does doing down during each few for from further had has have here how into its itself just more most must not only other our out over own same she should some such than that the their them then there these they this those through too under until very was were what when where which while who why will with would your you job role company work skills required preferred candidate experience years year ability knowledge strong good excellent team use using used including plus'.split(' '));
function cleanText(value) {if(typeof value!=='string') throw Error('INVALID_TEXT'); const text=value.replace(/\r/g,'').replace(/\0/g,'').trim(); if(text.length<40||text.length>MAX_TEXT) throw Error('INVALID_TEXT');return text;}
function words(value) {return String(value||'').toLowerCase().match(/[a-z][a-z+#.]{2,}/g)||[];}
function hasTerm(text,term) {const escaped=term.replace(/[.*+?^${}()|[\]\\]/g,'\\$&');return new RegExp(`(^|[^a-z0-9])${escaped}($|[^a-z0-9])`,'i').test(text);}
function terms(value) {return [...new Set(words(value).filter(x=>!stop.has(x)&&x.length>2))];}
function requirements(drive) {
  const source=`${drive.skills||''} ${drive.details||''}`;
  const required=skillTerms.filter(x=>hasTerm(source,x));
  const explicit=String(drive.skills||'').split(/[,;|\n]/).map(x=>x.trim().toLowerCase()).filter(x=>x.length>1&&x.length<45);
  return {required:[...new Set([...required,...explicit])].slice(0,30),preferred:skillTerms.filter(x=>hasTerm(String(drive.details||'').split(/preferred|nice to have/i).slice(1).join(' '),x)).slice(0,20)};
}
function sections(text) {
  const result={}; let current='Personal Information'; result[current]='';
  for(const line of text.split('\n')) {
    const key=headings.find(h=>line.trim().replace(/:$/,'').toLowerCase()===h.toLowerCase());
    if(key) {current=key;result[current]??='';} else result[current]+=(result[current]?'\n':'')+line;
  }
  return Object.fromEntries(Object.entries(result).map(([k,v])=>[k,v.trim()]));
}
function toText(parts) {return headings.filter(h=>typeof parts[h]==='string'&&parts[h].trim()).map(h=>`${h}\n${parts[h].trim()}`).join('\n\n');}
function scoreResume(resume,drive,evidence=resume,formatEvidence=false) {
  const text=cleanText(resume), original=cleanText(evidence), req=requirements(drive), jd=String(drive.details||'');
  const matched=req.required.filter(x=>hasTerm(text,x)&&hasTerm(original,x));
  const missing=req.required.filter(x=>!matched.includes(x));
  const jdTerms=terms(jd).filter(x=>x.length>=4).slice(0,40);
  const matchedKeywords=jdTerms.filter(x=>hasTerm(text,x)&&hasTerm(original,x));
  const parsed=sections(text);const project=parsed.Projects||'';const experience=`${parsed.Internships||''}\n${parsed['Work Experience']||''}`;
  const relevantProjects=req.required.filter(x=>hasTerm(project,x)&&hasTerm(original,x));
  const relevantExperience=req.required.filter(x=>hasTerm(experience,x)&&hasTerm(original,x));
  const structure=['Personal Information','Professional Summary','Education','Technical Skills','Projects'].filter(x=>!!parsed[x]);
  const component={skills:req.required.length?matched.length/req.required.length:0,projects:req.required.length?Math.min(1,(relevantProjects.length+relevantExperience.length)/Math.max(1,req.required.length)):0,keywords:jdTerms.length?matchedKeywords.length/jdTerms.length:0,structure:structure.length/5};
  const weights={skills:35,projects:25,keywords:20,structure:10,...(formatEvidence?{format:10}:{})};
  const denominator=Object.values(weights).reduce((a,b)=>a+b,0);
  const score=Math.round(100*Object.entries(weights).reduce((a,[k,w])=>a+w*(component[k]||0),0)/denominator);
  return {score,label:'Estimated ATS alignment, not an employer ATS result',weights,formatting:formatEvidence?'Assessed from supplied document evidence':'Not assessed: original layout evidence unavailable; other weights normalized to 100%',requiredSkills:req.required,preferredSkills:req.preferred,matchedSkills:matched,missingSkills:missing,relevantProjects,missingKeywords:jdTerms.filter(x=>!matchedKeywords.includes(x)),sectionCompleteness:Object.fromEntries(headings.map(h=>[h,!!parsed[h]])),formattingIssues:formatEvidence?[]:['Original layout not assessed'],suggestions:[...missing.slice(0,5).map(x=>`If genuinely qualified, add evidence of ${x}; otherwise treat it as a skill gap.`),...(!parsed.Projects?['Describe completed projects with concrete responsibilities.']:[]),...(!parsed.Education?['Add your actual education details.']:[])]};
}
function recommendations(analysis,drive) {
  const gaps=analysis.missingSkills.slice(0,3); const fallback=['role fundamentals','testing','portfolio documentation'];
  return Array.from({length:3},(_,i)=>{const topic=gaps[i]||fallback[i];return {title:`Practice ${topic} project`,problem:`Build a small demonstrable solution using ${topic}.`,technologyStack:[topic],requiredSkills:[topic],coreFeatures:['Implement a working example','Add tests','Document design decisions'],difficulty:['Beginner','Intermediate','Intermediate'][i],duration:['1 week','2 weeks','2 weeks'][i],relevance:`Practice for ${drive.role}; recommended future work, not a completed resume project.`};});
}
function validateSuggestions(data,original) {
  if(!data||!Array.isArray(data.suggestions)||data.suggestions.length<1||data.suggestions.length>15) throw Error('INVALID_SUGGESTIONS');
  return data.suggestions.map(x=>{
    if(!x||!['Professional Summary','Projects','Internships','Work Experience','Achievements'].includes(x.section)||typeof x.original!=='string'||!x.original.trim()||!original.includes(x.original)||typeof x.revised!=='string'||!x.revised.trim()||x.revised.length>1500||typeof x.reason!=='string'||!x.reason.trim()||x.reason.length>500) throw Error('INVALID_SUGGESTIONS');
    const numbers=s=>s.match(/\b\d+(?:\.\d+)?%?\b/g)||[];
    if(numbers(x.revised).some(n=>!numbers(x.original).includes(n))) throw Error('UNSUPPORTED_FACT');
    if(skillTerms.some(term=>hasTerm(x.revised,term)&&!hasTerm(original,term))) throw Error('UNSUPPORTED_FACT');
    const originalWords=new Set(words(x.original));
    const neutralEdits=new Set(['developed','designed','implemented','built','created','using','with','and','for','in','of','the','a','an','to','on','by','from','as','while','through']);
    if(words(x.revised).some(word=>!originalWords.has(word)&&!neutralEdits.has(word))) throw Error('UNSUPPORTED_FACT');
    return {section:x.section,original:x.original,revised:x.revised,reason:x.reason};
  });
}
const suggestionSchema={type:'OBJECT',properties:{suggestions:{type:'ARRAY',items:{type:'OBJECT',properties:{section:{type:'STRING'},original:{type:'STRING'},revised:{type:'STRING'},reason:{type:'STRING'}},required:['section','original','revised','reason']}}},required:['suggestions']};
async function extractFile(mime,base64) {
  if(typeof base64!=='string'||base64.length>Math.ceil(MAX_FILE*4/3)+20||!/^[-A-Za-z0-9+/=]+$/.test(base64)) throw Error('INVALID_FILE');
  const bytes=Buffer.from(base64,'base64');if(!bytes.length||bytes.length>MAX_FILE) throw Error('INVALID_FILE');
  if(mime==='application/pdf') {if(bytes.subarray(0,5).toString()!=='%PDF-') throw Error('INVALID_FILE');const {getDocument}=await import('pdfjs-dist/legacy/build/pdf.mjs');const task=getDocument({data:new Uint8Array(bytes),useSystemFonts:true});const pdf=await task.promise;const pages=[];for(let i=1;i<=Math.min(pdf.numPages,20);i++){const page=await pdf.getPage(i),content=await page.getTextContent();let lines=[],line='',previousY=null;for(const item of content.items){const y=item.transform?.[5];if(line&&y!=null&&previousY!=null&&Math.abs(y-previousY)>2){lines.push(line.trim());line='';}line+=(line?' ':'')+(item.str||'');if(y!=null)previousY=y;if(item.hasEOL){lines.push(line.trim());line='';previousY=null;}}if(line.trim())lines.push(line.trim());pages.push(lines.filter(Boolean).join('\n'));}await pdf.destroy();const text=pages.join('\n');if(text.trim().length<40)throw Error('SCANNED_PDF');return cleanText(text);}
  if(mime==='application/vnd.openxmlformats-officedocument.wordprocessingml.document') {if(bytes.subarray(0,2).toString()!=='PK') throw Error('INVALID_FILE');const result=await require('mammoth').extractRawText({buffer:bytes});return cleanText(result.value);}
  if(['image/png','image/jpeg','image/webp'].includes(mime)) {const valid=mime==='image/png'?bytes.subarray(0,8).equals(Buffer.from([137,80,78,71,13,10,26,10])):mime==='image/jpeg'?bytes[0]===255&&bytes[1]===216:bytes.subarray(0,4).toString()==='RIFF'&&bytes.subarray(8,12).toString()==='WEBP';if(!valid)throw Error('INVALID_FILE');return {image:base64,mime};}
  throw Error('INVALID_FILE');
}
async function exportResume(text,format) {
  const parsed=sections(cleanText(text));
  if(format==='DOCX') {const children=Object.keys(parsed).filter(h=>parsed[h]).flatMap(h=>[new Paragraph({text:h,heading:HeadingLevel.HEADING_2}),...parsed[h].split('\n').map(line=>new Paragraph({children:[new TextRun(line)]}))]);return {mime:'application/vnd.openxmlformats-officedocument.wordprocessingml.document',bytes:await Packer.toBuffer(new Document({sections:[{children}]}))};}
  if(format==='PDF') {const pdf=new PDFDocument({size:'A4',margin:48,info:{Title:'Resume'}});const chunks=[];pdf.on('data',c=>chunks.push(c));const done=new Promise((resolve,reject)=>{pdf.on('end',()=>resolve(Buffer.concat(chunks)));pdf.on('error',reject);});for(const h of Object.keys(parsed))if(parsed[h]) {pdf.font('Helvetica-Bold').fontSize(12).text(h);pdf.moveDown(0.3).font('Helvetica').fontSize(10).text(parsed[h]);pdf.moveDown(0.7);}pdf.end();return {mime:'application/pdf',bytes:await done};}
  throw Error('INVALID_FORMAT');
}
module.exports={MAX_TEXT,MAX_FILE,headings,cleanText,sections,toText,scoreResume,recommendations,validateSuggestions,suggestionSchema,extractFile,exportResume};
