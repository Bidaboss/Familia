// Plusieurs familles (récit 145): see familyScope.ts. A collectionGroup query keeps the documents
// of the family being served only (the family of today, or another one inside its twin), so a
// reminder, a notification or a clean-up never reaches into another family (non-fuite).
export { inRootFamily } from './familyScope';
