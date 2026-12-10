import { useEffect, useState } from "react";
import { ArrowDownLeft, ArrowLeftRight, ArrowUpRight, ChevronLeft, ChevronRight } from "lucide-react";
import { api, errorMessage } from "../api";
import { formatPaise } from "../money";
import { useToast } from "../toast";
import EmptyState from "../components/EmptyState";

export default function LedgerPage() {
  const [accounts, setAccounts] = useState([]);
  const [accountId, setAccountId] = useState("");
  const [page, setPage] = useState(0);
  const [ledger, setLedger] = useState(null);
  const [loading, setLoading] = useState(false);
  const { notify } = useToast();

  useEffect(() => {
    api.get("/accounts").then(({ data }) => {
      setAccounts(data);
      if (data[0]) setAccountId(String(data[0].id));
    }).catch((error) => notify(errorMessage(error), "error"));
  }, []);

  useEffect(() => {
    if (!accountId) return;
    setLoading(true);
    api.get(`/accounts/${accountId}/ledger`, { params: { page, size: 10, sort: "createdAt,desc" } })
      .then(({ data }) => setLedger(data))
      .catch((error) => notify(errorMessage(error), "error"))
      .finally(() => setLoading(false));
  }, [accountId, page]);

  if (!accounts.length) return <EmptyState title="No account ledger yet" message="Create an account to view its entries." />;
  return (
    <section className="panel table-panel">
      <div className="table-toolbar">
        <div><h2>Entries</h2><p>Every movement has a matching counter-entry.</p></div>
        <select className="compact-select" value={accountId} onChange={(event) => { setAccountId(event.target.value); setPage(0); }}>{accounts.map((account) => <option value={account.id} key={account.id}>{account.name}</option>)}</select>
      </div>
      {loading ? <div className="skeleton table-skeleton" /> : ledger?.content?.length ? (
        <>
          <div className="table-scroll"><table><thead><tr><th>TRANSACTION</th><th>ENTRY</th><th>DATE</th><th className="align-right">AMOUNT</th></tr></thead>
            <tbody>{ledger.content.map((entry) => (
              <tr key={entry.id}>
                <td><div className="table-main"><span className={`table-icon ${entry.type === "CREDIT" ? "credit" : "debit"}`}>{entry.type === "CREDIT" ? <ArrowDownLeft size={16} /> : <ArrowUpRight size={16} />}</span><span><strong>#{entry.transactionId}</strong><small>Ledger entry #{entry.id}</small></span></div></td>
                <td><span className={`badge ${entry.type === "CREDIT" ? "badge-green" : "badge-muted"}`}>{entry.type}</span></td>
                <td className="table-date">{new Date(entry.createdAt).toLocaleString("en-IN", { dateStyle: "medium", timeStyle: "short" })}</td>
                <td className={`align-right amount-cell ${entry.type === "CREDIT" ? "text-emerald" : ""}`}>{formatPaise(entry.amount)}</td>
              </tr>
            ))}</tbody>
          </table></div>
          <div className="pagination"><span>Page {page + 1} of {Math.max(ledger.totalPages, 1)} <span className="muted">· {ledger.totalElements} entries</span></span><div><button className="icon-button" disabled={page === 0} onClick={() => setPage((value) => Math.max(0, value - 1))}><ChevronLeft size={17} /></button><button className="icon-button" disabled={page + 1 >= ledger.totalPages} onClick={() => setPage((value) => value + 1)}><ChevronRight size={17} /></button></div></div>
        </>
      ) : <EmptyState title="No entries on this page" message="Deposits and transfers will appear in chronological order." />}
    </section>
  );
}
