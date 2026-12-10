import { Inbox } from "lucide-react";

export default function EmptyState({ title, message }) {
  return (
    <div className="empty-state">
      <span className="empty-icon"><Inbox size={20} /></span>
      <strong>{title}</strong>
      <span>{message}</span>
    </div>
  );
}
