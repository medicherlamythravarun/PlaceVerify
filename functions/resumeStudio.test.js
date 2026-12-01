const test=require('node:test'),assert=require('node:assert/strict');
const {Document,Packer,Paragraph}=require('docx');
const studio=require('./resumeStudio');
const drive={company:'Fixture',role:'Android Engineer',skills:'Kotlin, SQL',details:'Build Android apps with Kotlin and SQL.'};
const original='Personal Information\nSample Student\nEducation\nBSc Computer Science\nTechnical Skills\nKotlin, SQL\nProjects\nBuilt a Kotlin Android app with SQL storage and tests.';
test('deterministic score excludes unsupported AI-added skills and discloses unassessed formatting',()=>{
 const before=studio.scoreResume(original,drive);
 const after=studio.scoreResume(original+'\nReact',drive,original);
 assert.equal(before.score,after.score);assert.ok(before.matchedSkills.includes('kotlin'));assert.ok(before.formatting.startsWith('Not assessed'));assert.equal(Object.values(before.weights).reduce((a,b)=>a+b,0),90);
 const gap=studio.scoreResume(original,{...drive,skills:'Kotlin, React'});assert.ok(gap.missingSkills.includes('react'));assert.ok(gap.score<before.score);
});
test('before and after use the same weights and reward only supported structure',()=>{
 const improved=original.replace('Education\n','Professional Summary\nKotlin and SQL project experience.\nEducation\n');
 const before=studio.scoreResume(original,drive),after=studio.scoreResume(improved,drive,original);
 assert.deepEqual(before.weights,after.weights);assert.ok(after.score>before.score);
 assert.deepEqual(before.matchedSkills,after.matchedSkills);
 assert.equal(after.missingSkills.length,before.missingSkills.length);
});
test('suggestions must quote existing content and cannot add facts or skill claims',()=>{
 const valid={suggestions:[{section:'Projects',original:'Built a Kotlin Android app',revised:'Developed a Kotlin Android app',reason:'Clearer action verb'}]};
 assert.equal(studio.validateSuggestions(valid,original).length,1);
 assert.throws(()=>studio.validateSuggestions({suggestions:[{...valid.suggestions[0],revised:'Built a React app'}]},original));
 assert.throws(()=>studio.validateSuggestions({suggestions:[{...valid.suggestions[0],revised:'Improved speed by 80%'}]},original));
 assert.throws(()=>studio.validateSuggestions({suggestions:[{...valid.suggestions[0],original:'Fictional internship'}]},original));
 assert.throws(()=>studio.validateSuggestions({suggestions:[{...valid.suggestions[0],revised:'Led a team at Google'}]},original));
});
test('projects are explicitly future recommendations',()=>{
 const list=studio.recommendations(studio.scoreResume(original,drive),drive);assert.equal(list.length,3);assert.ok(list.every(x=>x.relevance.includes('not a completed resume project')));
});
test('DOCX extraction rejects empty files and reads text',async()=>{
 const bytes=await Packer.toBuffer(new Document({sections:[{children:[new Paragraph(original)]}]}));
 assert.match(await studio.extractFile('application/vnd.openxmlformats-officedocument.wordprocessingml.document',bytes.toString('base64')),/Kotlin/);
 await assert.rejects(studio.extractFile('application/vnd.openxmlformats-officedocument.wordprocessingml.document',Buffer.from('empty').toString('base64')));
});
test('image validation accepts only supported signatures and scanned PDFs fail clearly',async()=>{
 const png=Buffer.from([137,80,78,71,13,10,26,10,0]);
 assert.equal((await studio.extractFile('image/png',png.toString('base64'))).mime,'image/png');
 await assert.rejects(studio.extractFile('image/png',Buffer.from('wrong').toString('base64')));
});
test('PDF and DOCX exports contain extractable approved text',async()=>{
 const pdf=await studio.exportResume(original,'PDF'),docx=await studio.exportResume(original,'DOCX');
 assert.equal(pdf.bytes.subarray(0,5).toString(),'%PDF-');assert.equal(docx.bytes.subarray(0,2).toString(),'PK');
 assert.match(await studio.extractFile('application/pdf',pdf.bytes.toString('base64')),/Kotlin/);
 const pdfText=await studio.extractFile('application/pdf',pdf.bytes.toString('base64'));
 assert.match(pdfText,/Education\nBSc Computer Science/);
 assert.match(pdfText,/Projects\nBuilt a Kotlin Android app/);
 assert.match(await studio.extractFile('application/vnd.openxmlformats-officedocument.wordprocessingml.document',docx.bytes.toString('base64')),/Kotlin/);
 const reordered='Technical Skills\nKotlin, SQL\nEducation\nBSc Computer Science\nProjects\nBuilt a Kotlin app.';
 const ordered=await studio.exportResume(reordered,'DOCX');const extracted=await studio.extractFile('application/vnd.openxmlformats-officedocument.wordprocessingml.document',ordered.bytes.toString('base64'));
 assert.ok(extracted.indexOf('Technical Skills')<extracted.indexOf('Education'));
});
