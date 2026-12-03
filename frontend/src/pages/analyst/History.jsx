import { PageHeader } from '../../components/ui.jsx';
import CaseList from '../../components/CaseList.jsx';

export default function InvestigationHistory() {
  return (
    <>
      <PageHeader title="Investigation history" subtitle="Resolved cases (approved, rejected or closed)" />
      <CaseList initialFilter="HISTORY" />
    </>
  );
}
