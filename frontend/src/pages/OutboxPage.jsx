import { useEffect, useState } from "react";
import { CheckCircle2, Clock3, RefreshCw } from "lucide-react";
import { api, errorMessage } from "../api";
import { useToast } from "../toast";
import EmptyState from "../components/EmptyState";

export default function OutboxPage() {
  const [events, setEvents] = useState([]);
  const [loading, setLoading] = useState(true);
  const { notify } = useToast();

  async function refresh() {
    try {
      setLoading(true);
      const { data } = await api.get("/outbox", { params: { limit: 50 } });
      setEvents(data);
    } catch (error) {
      notify(errorMessage(error), "error");
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => { refresh(); }, []);

  return (
    <section className="panel table-panel">
      <div className="table-toolbar"><div><h2>Outbox events</h2><p>Persisted with each transaction, published in batches.</p></div><button className="button-secondary" onClick={refresh} disabled={loading}><RefreshCw size={16} /> Refresh</button></div>
      {loading ? <div className="skeleton table-skeleton" /> : events.length ? <div className="table-scroll"><table><thead><tr><th>EVENT</th><th>TRANSACTION</th><th>CREATED</th><th>STATUS</th></tr></thead><tbody>{events.map((event) => (
        <tr key={event.id}><td><div className="table-main"><span className="table-icon event"><CheckCircle2 size={16} /></span><span><strong>{event.eventType}</strong><small>Event #{event.id}</small></span></div></td><td>#{event.aggregateId}</td><td className="table-date">{new Date(event.createdAt).toLocaleString("en-IN", { dateStyle: "medium", timeStyle: "short" })}</td><td><span className={`badge ${event.published ? "badge-green" : "badge-muted"}`}>{event.published ? <CheckCircle2 size={13} /> : <Clock3 size={13} />}{event.published ? "Published" : "Pending"}</span></td></tr>
      ))}</tbody></table></div> : <EmptyState title="No events yet" message="Transaction events appear here after your first deposit or transfer." />}
    </section>
  );
}
