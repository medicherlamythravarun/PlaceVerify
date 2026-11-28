const test=require('node:test'); const assert=require('node:assert/strict'); const {eligibility}=require('./eligibility');
test('eligibility requires complete data and checks each criterion',()=>{
 const c={branches:['CSE'],minimumCgpa:7,graduationYear:2027,maxBacklogs:0}; const p={branch:'cse',cgpa:7,graduationYear:2027,activeBacklogs:0};
 assert.equal(eligibility(p,c).status,'ELIGIBLE');
 assert.equal(eligibility({...p,activeBacklogs:1},c).status,'NOT_ELIGIBLE');
 assert.equal(eligibility({...p,cgpa:6},c).status,'NOT_ELIGIBLE');
 assert.equal(eligibility({...p,branch:'ECE'},c).status,'NOT_ELIGIBLE');
 assert.equal(eligibility({...p,graduationYear:2028},c).status,'NOT_ELIGIBLE');
 assert.equal(eligibility({},c).status,'INSUFFICIENT_INFORMATION');
 assert.equal(eligibility(p,{}).status,'INSUFFICIENT_INFORMATION');
});
