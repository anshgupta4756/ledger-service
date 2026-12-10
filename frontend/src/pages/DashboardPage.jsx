import { useEffect, useState } from "react";
import { ArrowDownLeft, ArrowUpRight, Plus, WalletCards } from "lucide-react";
import { Link } from "react-router-dom";
import { api, errorMessage } from "../api";
import { useToast } from "../toast";
import { useAuth } from "../auth";
import { formatPaise } from "../money";
import EmptyState from "../components/EmptyState";
import LoadingButton from "../components/LoadingButton";

export default function DashboardPage() {
  const [accounts, setAccounts] = useState([]);
  const [activity, setActivity] = useState([]);
  const [accountName, setAccountName] = useState("");
  const [showCreate, setShowCreate] = useState(false);
  const [loading, setLoading] = useState(true);
  const [creating, setCreating] = useState(false);
  const { email } = useAuth();
  const { notify } = useToast();

  async function refresh() {
    setLoading(true);
    try {
      const { data } = await api.get("/accounts");
      setAccounts(data);
      const pages = await Promise.all(data.map((account) => api.get(`/accounts/${account.id}/ledger`, { params: { page: 0, size: 5, sort: "createdAt,desc" } })));
      setActivity(pages.flatMap((page) => page.data.content).sort((a, b) => new Date(b.createdAt) - new Date(a.createdAt)).slice(0, 6));
    } catch (error) {
      notify(errorMessage(error), "error");
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => { refresh(); }, []);

  async function createAccount(event) {
    event.preventDefault();
    setCreating(true);
    try {
      await api.post("/accounts", { name: accountName });
      setAccountName("");
      setShowCreate(false);
      notify("Account created.");
      await refresh();
    } catch (error) {
      notify(errorMessage(error), "error");
    } finally {
      setCreating(false);
    }
  }

  const total = accounts.reduce((sum, account) => sum + BigInt(account.balance), 0n);
  return (
    <div className="page-stack">
      <section className="hero-card">
        <div className="hero-copy">
          <div className="eyebrow">TOTAL CUSTOMER BALANCE</div>
          <div className="hero-amount">{formatPaise(total)}</div>
          <div className="hero-caption">Across {accounts.length} {accounts.length === 1 ? "account" : "accounts"}</div>
        </div>
        <div className="hero-decoration"><div className="orb orb-one" /><div className="orb orb-two" /><WalletCards size={72} strokeWidth={1} /></div>
        <div className="hero-owner"><span className="online-dot" /> Owned by {email || "you"} <span className="hero-owner-divider">·</span> Ledger verified</div>
      </section>

      <section className="section-block">
        <div className="section-heading">
          <div><h2>Your accounts</h2><p>Balances are stored as integer paise.</p></div>
          <button className="button-secondary" onClick={() => setShowCreate((value) => !value)}><Plus size={17} /> New account</button>
        </div>
        {showCreate && <form className="inline-create" onSubmit={createAccount}><input required maxLength={120} placeholder="Account name" value={accountName} onChange={(event) => setAccountName(event.target.value)} /><LoadingButton className="button-primary" loading={creating}>Create</LoadingButton></form>}
        {loading ? <div className="card-grid">{[1, 2].map((item) => <div className="skeleton account-skeleton" key={item} />)}</div> : accounts.length ? (
          <div className="card-grid">
            {accounts.map((account, index) => (
              <article className={`account-card account-card-${index % 3}`} key={account.id}>
                <div className="account-card-top"><span className="account-icon"><WalletCards size={18} /></span><span className="badge badge-green">Active</span></div>
                <div className="account-name">{account.name}</div>
                <div className="account-balance">{formatPaise(account.balance)}</div>
                <div className="account-meta"><span>Account #{account.id}</span><span>·</span><span>{email || "Personal"}</span></div>
              </article>
            ))}
          </div>
        ) : <EmptyState title="No accounts yet" message="Create an account to start using your ledger." />}
      </section>

      <section className="section-block">
        <div className="section-heading"><div><h2>Recent activity</h2><p>Your latest account entries.</p></div><Link className="text-link" to="/ledger">View ledger <ArrowUpRight size={15} /></Link></div>
        {loading ? <div className="skeleton list-skeleton" /> : activity.length ? (
          <div className="panel activity-list">
            {activity.map((entry) => (
              <div className="activity-row" key={entry.id}>
                <span className={`activity-icon ${entry.type === "CREDIT" ? "credit" : "debit"}`}>{entry.type === "CREDIT" ? <ArrowDownLeft size={17} /> : <ArrowUpRight size={17} />}</span>
                <div className="activity-title"><strong>{entry.type === "CREDIT" ? "Money received" : "Money sent"}</strong><span>Transaction #{entry.transactionId}</span></div>
                <time>{new Date(entry.createdAt).toLocaleDateString("en-IN", { day: "numeric", month: "short" })}</time>
                <strong className={entry.type === "CREDIT" ? "text-emerald" : ""}>{entry.type === "CREDIT" ? "+" : "−"}{formatPaise(entry.amount)}</strong>
              </div>
            ))}
          </div>
        ) : <EmptyState title="Your activity will appear here" message="Make a deposit or transfer to see ledger entries." />}
      </section>
    </div>
  );
}
