import { Link, useParams } from 'react-router-dom';
import useApi from '../../hooks/useApi.js';
import { Card, Loadable, PageHeader } from '../../components/ui.jsx';
import { CustomerRiskExplanation } from '../../components/RiskExplanation.jsx';
import { dt } from '../../utils/format.js';

export default function RiskAnalysis() {
  const { id } = useParams();
  const state = useApi(`/api/transactions/${id}/risk`);
  return (
    <>
      <PageHeader title="Fraud risk analysis" subtitle="How TrustGraph AI assessed this transfer" actions={<Link to={`/transactions/${id}`} className="btn-secondary">Back to receipt</Link>} />
      <Loadable state={state}>{(r) => <Card title={`${r.reference} - analysed ${dt(r.analysedAt)}`}><CustomerRiskExplanation risk={r} /></Card>}</Loadable>
    </>
  );
}
