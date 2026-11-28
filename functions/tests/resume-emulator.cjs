const assert=require('node:assert/strict');const {initializeApp}=require('firebase-admin/app');const {getAuth}=require('firebase-admin/auth');const {getFirestore}=require('firebase-admin/firestore');
if(process.env.FIRESTORE_EMULATOR_HOST!=='127.0.0.1:8081'||process.env.FIREBASE_AUTH_EMULATOR_HOST!=='127.0.0.1:9098')throw Error('Isolated emulators required');
initializeApp({projectId:'demo-placeverify'});const auth=getAuth(),db=getFirestore();
const appCheck='eyJhbGciOiJub25lIn0.eyJzdWIiOiJlbXVsYXRvci10ZXN0In0.';
async function login(name,role,collegeId){const email=`${name}@example.test`,password='LocalTesting123!';const u=await auth.createUser({email,password});await auth.setCustomUserClaims(u.uid,{role,collegeId});const r=await fetch('http://127.0.0.1:9098/identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key=emulator',{method:'POST',headers:{'content-type':'application/json'},body:JSON.stringify({email,password,returnSecureToken:true})});return {uid:u.uid,token:(await r.json()).idToken};}
async function call(name,token,data){const r=await fetch(`http://127.0.0.1:5002/demo-placeverify/us-central1/${name}`,{method:'POST',headers:{'content-type':'application/json',authorization:`Bearer ${token}`,'X-Firebase-AppCheck':appCheck},body:JSON.stringify({data}),signal:AbortSignal.timeout(200000)});return {status:r.status,body:await r.json()};}
(async()=>{
 const a=await login('resume-a','STUDENT','a'),b=await login('resume-b','STUDENT','b'),same=await login('resume-same','STUDENT','a'),officer=await login('resume-officer','PLACEMENT_OFFICER','a');
 await db.doc('placementDrives/resume-drive').set({collegeId:'a',status:'APPROVED',verified:true,companyName:'Fixture Company',role:'Android Engineer',details:'Build Kotlin Android apps with SQL and testing.',skills:'Kotlin, SQL',package:'8 LPA',hiringType:'On-Campus'});
 await db.doc('placementDrives/rejected-resume-drive').set({collegeId:'a',status:'REJECTED',verified:true,companyName:'Rejected',role:'Engineer'});
 const text='Personal Information\nSample Student\nEducation\nBSc Computer Science\nTechnical Skills\nKotlin, SQL\nProjects\nBuilt a Kotlin Android app with SQL storage and testing.';
 assert.notEqual((await call('analyzeResume',b.token,{placementDriveId:'resume-drive',text})).status,200);
 assert.notEqual((await call('analyzeResume',officer.token,{placementDriveId:'resume-drive',text})).status,200);
 assert.notEqual((await call('analyzeResume',a.token,{placementDriveId:'rejected-resume-drive',text})).status,200);
 assert.notEqual((await call('analyzeResume',a.token,{placementDriveId:'resume-drive',text,company:'Fake'})).status,200);
 const created=await call('analyzeResume',a.token,{placementDriveId:'resume-drive',text});assert.equal(created.status,200);const id=created.body.result.versionId;assert.ok(id);const before=created.body.result.analysis.score;
 assert.notEqual((await call('getResumeVersion',same.token,{versionId:id})).status,200);
 assert.notEqual((await call('getResumeVersion',b.token,{versionId:id})).status,200);
 assert.equal((await call('listResumeVersions',a.token,{})).body.result.versions.length,1);
 assert.notEqual((await call('exportApprovedResume',a.token,{versionId:id,format:'PDF'})).status,200);
 const recalc=await call('recalculateResumeScore',a.token,{versionId:id,text});assert.equal(recalc.status,200);assert.equal(recalc.body.result.analysis.score,before);
 const projects=await call('recommendResumeProjects',a.token,{versionId:id});assert.equal(projects.body.result.projects.length,3);
 assert.equal((await call('manageResumeVersion',a.token,{versionId:id,action:'APPROVE',confirm:true})).status,200);
 for(const format of ['PDF','DOCX']){const result=await call('exportApprovedResume',a.token,{versionId:id,format});assert.equal(result.status,200);assert.ok(result.body.result.base64.length>100);}
 const clone=await call('manageResumeVersion',a.token,{versionId:id,action:'CLONE'});assert.equal(clone.status,200);assert.notEqual(clone.body.result.versionId,id);
 assert.equal((await call('manageResumeVersion',a.token,{versionId:clone.body.result.versionId,action:'DELETE'})).status,200);
 assert.equal((await call('listResumeVersions',a.token,{})).body.result.versions.length,1);
 console.log(`RESUME_EMULATOR: authorization, college restriction, history, approval, export and delete passed; synthetic score ${before}`);
 if(process.env.RUN_LIVE_RESUME==='1'){const result=await call('optimizeResume',a.token,{versionId:id});if(result.status!==200){console.log(`RESUME_LIVE: HTTP ${result.status}`);process.exitCode=1;}else{assert.ok(result.body.result.suggestions.length>0);console.log(`RESUME_LIVE: HTTP 200; validated suggestions ${result.body.result.suggestions.length}`);}}
 if(process.env.RESUME_TEST_IMAGE){const bytes=require('node:fs').readFileSync(process.env.RESUME_TEST_IMAGE);const result=await call('extractResume',a.token,{mime:'image/png',base64:bytes.toString('base64')});if(result.status!==200){console.log(`RESUME_IMAGE: HTTP ${result.status}`);process.exitCode=1;}else{const text=result.body.result.text||'';assert.match(text,/Kotlin/i);assert.match(text,/SQL/i);console.log('RESUME_IMAGE: HTTP 200; synthetic resume text extracted');}}
})().catch(e=>{console.log(`RESUME_EMULATOR: failed (${e.name})`);process.exitCode=1});
