import { useEffect, useState } from "react";
import { ArrowDownLeft, ArrowLeftRight, ArrowUpRight, RefreshCw } from "lucide-react";
import { api, errorMessage } from "../api";
import { formatPaise, parseRupeesToPaise } from "../money";
import { useToast } from "../toast";
import EmptyState from "../components/EmptyState";
import LoadingButton from "../components/LoadingButton";

export default function TransactionsPage() {
  const [mode, setMode] = useState("deposit");
  const [accounts, setAccounts] = useState([]);
  const [accountId, setAccountId] = useState("");
  const [fromAccountId, setFromAccountId] = useState("");
  const [toAccountId, setToAccountId] = useState("");
  const [amount, setAmount] = useState("");
  const [loading, setLoading] = useState(false);
  const [lastRequest, setLastRequest] = useState(null);
  const { notify } = useToast();

  useEffect(() => {
    api.get("/accounts").then(({ data }) => {
      setAccounts(data);
      if (data[0]) { setAccountId(String(data[0].id)); setFromAccountId(String(data[0].id)); }
      if (data[1]) setToAccountId(String(data[1].id));
      else if (data[0]) setToAccountId(String(data[0].id));
    }).catch((error) => notify(errorMessage(error), "error"));
  }, []);

  async function send(request = null) {
    const body = request?.body || (mode === "deposit"
      ? { accountId: Number(accountId), amount: parseRupeesToPaise(amount) }
      : { fromAccountId: Number(fromAccountId), toAccountId: Number(toAccountId), amount: parseRupeesToPaise(amount) });
    const url = mode === "deposit" ? "/deposits" : "/transfers";
    const key = request?.key || crypto.randomUUID();
    setLoading(true);
    setLastRequest({ mode, url, key, body });
    try {
      const { data } = await api.post(url, body, { headers: { "Idempotency-Key": key } });
      notify(`Transaction #${data.id} recorded: ${formatPaise(data.amount)}.`);
    } catch (error) {
      notify(errorMessage(error), "error");
    } finally {
      setLoading(false);
    }
  }

  async function submit(event) {
    event.preventDefault();
    try { await send(); } catch (error) { notify(error.message, "error"); }
  }

  if (!accounts.length) return <EmptyState title="Create an account first" message="A customer account is required before moving money." />;
  return (
    <div className="transaction-layout">
      <section className="panel transaction-panel">
        <div className="mode-tabs">
          <button className={mode === "deposit" ? "selected" : ""} onClick={() => { setMode("deposit"); setLastRequest(null); }}><ArrowDownLeft size={17} /> Deposit</button>
          <button className={mode === "transfer" ? "selected" : ""} onClick={() => { setMode("transfer"); setLastRequest(null); }}><ArrowLeftRight size={17} /> Transfer</button>
        </div>
        <div className="form-intro"><span className="large-icon">{mode === "deposit" ? <ArrowDownLeft /> : <ArrowLeftRight />}</span><h2>{mode === "deposit" ? "Add funds" : "Send money"}</h2><p>{mode === "deposit" ? "Record a balanced deposit into your account." : "Move funds securely between your accounts."}</p></div>
        <form className="form-stack" onSubmit={submit}>
          {mode === "deposit" ? (
            <label>Deposit to<select required value={accountId} onChange={(event) => setAccountId(event.target.value)}>{accounts.map((account) => <option key={account.id} value={account.id}>{account.name} · {formatPaise(account.balance)}</option>)}</select></label>
          ) : (
            <div className="form-grid">
              <label>From<select required value={fromAccountId} onChange={(event) => setFromAccountId(event.target.value)}>{accounts.map((account) => <option key={account.id} value={account.id}>{account.name} · {formatPaise(account.balance)}</option>)}</select></label>
              <label>To<select required value={toAccountId} onChange={(event) => setToAccountId(event.target.value)}>{accounts.map((account) => <option key={account.id} value={account.id}>{account.name} · {formatPaise(account.balance)}</option>)}</select></label>
            </div>
          )}
          <label>Amount<input required inputMode="decimal" pattern="\d+(\.\d{1,2})?" placeholder="0.00" value={amount} onChange={(event) => setAmount(event.target.value)} /><span className="input-hint">Amount in INR · up to two decimal places</span></label>
          <LoadingButton className="button-primary full-width" loading={loading}>{mode === "deposit" ? "Confirm deposit" : "Review transfer"} <ArrowUpRight size={17} /></LoadingButton>
        </form>
        {lastRequest && <button className="retry-button" disabled={loading} onClick={() => send(lastRequest)}><RefreshCw size={15} /> Retry with same key</button>}
      </section>
      <aside className="side-note">
        <div className="eyebrow">BUILT FOR RELIABILITY</div>
        <h3>One request.<br /><span>One movement.</span></h3>
        <p>Every submission has an idempotency key. Retrying the same request returns its original result instead of moving money twice.</p>
        {lastRequest && <div className="key-display"><span>LAST IDEMPOTENCY KEY</span><code>{lastRequest.key}</code></div>}
        <div className="note-divider" />
        <div className="note-row"><span className="online-dot" /> Double-entry balance always preserved</div>
      </aside>
    </div>
  );
}
