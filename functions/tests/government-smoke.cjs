const assert=require('node:assert/strict'); const crypto=require('node:crypto');
const {initializeApp}=require('firebase-admin/app'); const {getAuth}=require('firebase-admin/auth'); const {getFirestore}=require('firebase-admin/firestore');
if(process.env.FIRESTORE_EMULATOR_HOST!=='127.0.0.1:8081'||process.env.FIREBASE_AUTH_EMULATOR_HOST!=='127.0.0.1:9098') throw Error('Isolated emulators required');
initializeApp({projectId:'demo-placeverify'}); const auth=getAuth(),db=getFirestore();
const appCheck='eyJhbGciOiJub25lIn0.eyJzdWIiOiJlbXVsYXRvci10ZXN0In0.';
async function call(token,data) {const r=await fetch('http://127.0.0.1:5002/demo-placeverify/us-central1/searchCompanyRegistry',{method:'POST',headers:{'content-type':'application/json',authorization:`Bearer ${token}`,'X-Firebase-AppCheck':appCheck},body:JSON.stringify({data})}); const body=await r.json(); if(!r.ok) throw Error('Callable returned '+r.status); return body.result;}
(async()=>{const email='gov-smoke@example.test',password='LocalTesting123!';const user=await auth.createUser({email,password});await auth.setCustomUserClaims(user.uid,{role:'STUDENT',collegeId:'a'});
const sign=await fetch('http://127.0.0.1:9098/identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key=emulator',{method:'POST',headers:{'content-type':'application/json'},body:JSON.stringify({email,password,returnSecureToken:true})}); const token=(await sign.json()).idToken;
const cin='U27900GJ2025PTC166696';let a=await call(token,{mode:'identifier',query:cin});assert.equal(a.state,'OFFICIAL');assert.equal(a.records[0].identifier,cin);assert.equal(a.records[0].legalName,'EMSGLOB TECHNOLOGIES PRIVATE LIMITED');assert.ok(a.records[0].retrievedAt);assert.ok(a.records[0].resourceUpdatedAt);
let b=await call(token,{mode:'identifier',query:cin});assert.equal(b.state,'CACHED');assert.equal(b.records[0].retrievedAt,a.records[0].retrievedAt);
let name=await call(token,{mode:'name',query:'EMSGLOB TECHNOLOGIES PRIVATE LIMITED'});assert.equal(name.records[0].identifier,cin);
let missing=await call(token,{mode:'identifier',query:'U00000ZZ1900PTC000000'});assert.equal(missing.records.length,0);
const cacheKey=crypto.createHash('sha256').update('identifier|'+cin).digest('hex');await db.doc('governmentRegistryQueries/'+cacheKey).update({checkedAtMs:Date.now()-8*86400000});
let stale=await call(token,{mode:'identifier',query:cin});assert.equal(stale.state,'OFFICIAL');assert.equal(stale.records[0].identifier,cin);
console.log('PASS: live exact CIN/name, missing result, normalization, cache reuse, stale refresh, source metadata');})().catch(e=>{console.error('Smoke test failed:',e.message);process.exitCode=1});
