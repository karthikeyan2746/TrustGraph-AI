import { PageHeader, EmptyState } from '../../components/ui.jsx';
import CaseList from '../../components/CaseList.jsx';
import { Briefcase } from 'lucide-react';

export default function Investigation() {
  return (
    <>
      <PageHeader title="Transaction investigation" subtitle="Transfers held for review (REVIEW_PENDING) and cases in progress" />
      <CaseList initialFilter="ACTIVE" empty={<EmptyState icon={Briefcase} title="Queue is clear" hint="No transactions are awaiting review. High-risk transfers appear here automatically." />} />
    </>
  );
}
