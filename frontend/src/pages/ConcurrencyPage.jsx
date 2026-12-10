import { useEffect, useState } from "react";
import { Activity, ArrowRight, Check, ShieldCheck, X } from "lucide-react";
import { api, errorMessage } from "../api";
import { formatPaise, parseRupeesToPaise } from "../money";
import { useToast } from "../toast";
import LoadingButton from "../components/LoadingButton";
import EmptyState from "../components/EmptyState";

export default function ConcurrencyPage() {
  const [accounts, setAccounts] = useState([]);
  const [fromAccountId, setFromAccountId] = useState("");
  const [toAccountId, setToAccountId] = useState("");
  const [amount, setAmount] = useState("10.00");
  const [count, setCount] = useState("20");
  const [loading, setLoading] = useState(false);
  const [result, setResult] = useState(null);
  const { notify } = useToast();

  useEffect(() => {
    api.get("/accounts").then(({ data }) => {
      setAccounts(data);
      if (data[0]) setFromAccountId(String(data[0].id));
      if (data[1]) setToAccountId(String(data[1].id));
    }).catch((error) => notify(errorMessage(error), "error"));
  }, []);

  async function submit(event) {
    event.preventDefault();
    try {
      setLoading(true);
      setResult(null);
      const { data } = await api.post("/demo/concurrency", {
        fromAccountId: Number(fromAccountId),
        toAccountId: Number(toAccountId),
        amount: parseRupeesToPaise(amount),
        count: Number(count),
      });
      setResult(data);
      notify("Concurrency run completed.");
    } catch (error) {
      notify(error.response ? errorMessage(error) : error.message, "error");
    } finally {
      setLoading(false);
    }
  }

  if (accounts.length < 2) return <EmptyState title="Two accounts required" message="Create at least two accounts before running concurrent transfers." />;
  const balanced = result?.audit?.debitsEqualCredits;
  return (
    <div className="concurrency-layout">
      <section className="panel demo-form-panel">
        <div className="panel-kicker"><Activity size={16} /> CONTROLLED LOAD</div>
        <h2>Stress the transfer path</h2><p className="muted">Every worker uses the real transfer service and ordered pessimistic locks.</p>
        <form className="form-stack" onSubmit={submit}>
          <label>From account<select required value={fromAccountId} onChange={(event) => setFromAccountId(event.target.value)}>{accounts.map((account) => <option value={account.id} key={account.id}>{account.name} · {formatPaise(account.balance)}</option>)}</select></label>
          <label>To account<select required value={toAccountId} onChange={(event) => setToAccountId(event.target.value)}>{accounts.map((account) => <option value={account.id} key={account.id}>{account.name}</option>)}</select></label>
          <div className="form-grid"><label>Per transfer<input required inputMode="decimal" value={amount} onChange={(event) => setAmount(event.target.value)} /></label><label>Concurrent requests<input required type="number" min="1" max="500" value={count} onChange={(event) => setCount(event.target.value)} /></label></div>
          <LoadingButton className="button-primary full-width" loading={loading}>Run concurrency demo <ArrowRight size={17} /></LoadingButton>
        </form>
      </section>
      <section className="result-column">
        {result ? (
          <>
            <div className={`balance-banner ${balanced ? "is-balanced" : "is-unbalanced"}`}><span className="balance-icon">{balanced ? <Check size={20} /> : <X size={20} />}</span><div><strong>{balanced ? "Ledger balanced" : "Ledger mismatch"}</strong><span>{balanced ? "Debits equal credits across your ledger." : "The audit found a debit/credit discrepancy."}</span></div><span className="balance-equation">{formatPaise(result.audit.totalDebits)} = {formatPaise(result.audit.totalCredits)}</span></div>
            <div className="result-stats"><Stat label="Succeeded" value={result.succeeded} tone="green" /><Stat label="Insufficient funds" value={result.rejected} tone="amber" /><Stat label="Failed" value={result.failed} tone="red" /><Stat label="Elapsed" value={`${result.elapsedMs} ms`} /></div>
            <div className="panel result-detail"><div><span>REQUESTS</span><strong>{result.succeeded + result.rejected + result.failed}</strong></div><div><span>ACCOUNT DISCREPANCIES</span><strong>{result.audit.balanceDiscrepancies.length}</strong></div><ShieldCheck size={22} /></div>
          </>
        ) : <div className="panel result-placeholder"><span className="placeholder-icon"><Activity size={25} /></span><h3>Your results will appear here</h3><p>Run a batch of concurrent transfers to see exactly how the ledger handles contention.</p></div>}
      </section>
    </div>
  );
}

function Stat({ label, value, tone = "" }) {
  return <div className="stat-card"><span>{label}</span><strong className={tone ? `stat-${tone}` : ""}>{value}</strong></div>;
}
