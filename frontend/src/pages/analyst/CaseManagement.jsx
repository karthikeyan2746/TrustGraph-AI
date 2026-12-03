import { PageHeader } from '../../components/ui.jsx';
import CaseList from '../../components/CaseList.jsx';

export default function CaseManagement() {
  return (
    <>
      <PageHeader title="Case management" subtitle="All fraud cases with status filters" />
      <CaseList initialFilter="ALL" filters={[['ALL', 'All cases'], ['ACTIVE', 'Active'], ['OPEN', 'Open'], ['IN_REVIEW', 'In review'], ['ESCALATED', 'Escalated'], ['APPROVED', 'Approved'], ['REJECTED', 'Rejected']]} />
    </>
  );
}
