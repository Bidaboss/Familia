// Les comptes (récit 16 bis) left the app on 01/12/2026: the family uses Tricount. The expenses already
// written stay at expenseBooks/{containerType}_{containerId}, out of the trip or the event, read only
// (firestore.rules); they are only removed with their container, so that nothing of it is left behind.
import type { Firestore } from 'firebase-admin/firestore';

export type ExpenseContainerType = 'trip' | 'event';

/** The id of the book of a container: one per container, found without a query. */
export function expenseBookId(containerType: ExpenseContainerType, containerId: string): string {
  return `${containerType}_${containerId}`;
}

/** Removes the accounts of a container, with their expenses, history, reimbursements and daily notice. */
export async function deleteExpenseBook(db: Firestore, containerType: ExpenseContainerType, containerId: string): Promise<void> {
  const id = expenseBookId(containerType, containerId);
  await db.recursiveDelete(db.collection('expenseBooks').doc(id));
  await db.collection('expenseNotices').doc(id).delete();
}
