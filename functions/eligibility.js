function eligibility(profile, criteria) {
 const reasons=[];
 if (!profile || !criteria || !Array.isArray(criteria.branches) || !criteria.branches.length || !Number.isFinite(criteria.minimumCgpa) || !Number.isInteger(criteria.graduationYear) || !Number.isInteger(criteria.maxBacklogs) || !Number.isFinite(profile.cgpa) || !Number.isInteger(profile.graduationYear) || !Number.isInteger(profile.activeBacklogs) || typeof profile.branch !== 'string' || !profile.branch.trim()) return {status:'INSUFFICIENT_INFORMATION', reasons:['Required academic or eligibility information is missing.']};
 if (!criteria.branches.some(b=>b.trim().toLowerCase()===profile.branch.trim().toLowerCase())) reasons.push('Branch does not match.');
 if (profile.cgpa < criteria.minimumCgpa) reasons.push('CGPA is below the minimum.');
 if (profile.graduationYear !== criteria.graduationYear) reasons.push('Graduation year does not match.');
 if (profile.activeBacklogs > criteria.maxBacklogs) reasons.push('Active backlogs exceed the limit.');
 return {status:reasons.length ? 'NOT_ELIGIBLE' : 'ELIGIBLE', reasons};
}
module.exports={eligibility};
