import { Link, NavLink, Outlet, useLocation, useNavigate } from "react-router-dom";
import { Activity, ArrowLeftRight, Boxes, ChartNoAxesCombined, CircleHelp, LayoutDashboard, LogOut, WalletCards } from "lucide-react";
import { useAuth } from "../auth";

const links = [
  { to: "/", label: "Overview", icon: LayoutDashboard, end: true },
  { to: "/transactions", label: "Move money", icon: ArrowLeftRight },
  { to: "/ledger", label: "Ledger", icon: Activity },
  { to: "/concurrency", label: "Concurrency lab", icon: ChartNoAxesCombined },
  { to: "/outbox", label: "Event outbox", icon: Boxes },
];

const titles = {
  "/": ["Good to see you", "Your money, clearly accounted for."],
  "/transactions": ["Move money", "Deposits and transfers, recorded once."],
  "/ledger": ["Account ledger", "A clear, append-only record of every entry."],
  "/concurrency": ["Concurrency lab", "See ordered account locks protect balances."],
  "/outbox": ["Event outbox", "Track events delivered to your message broker."],
};

export default function AppLayout() {
  const { email, logout } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [title, subtitle] = titles[location.pathname] || titles["/"];
  return (
    <div className="app-shell">
      <aside className="sidebar">
        <Link className="brand" to="/">
          <span className="brand-mark"><WalletCards size={21} /></span>
          <span>ledger<span className="brand-dot">.</span></span>
        </Link>
        <div className="workspace-label">WORKSPACE</div>
        <nav className="nav-list">
          {links.map(({ to, label, icon: Icon, end }) => (
            <NavLink key={to} to={to} end={end} className={({ isActive }) => `nav-link ${isActive ? "active" : ""}`}>
              <Icon size={18} strokeWidth={1.8} /> <span>{label}</span>
            </NavLink>
          ))}
        </nav>
        <div className="sidebar-bottom">
          <div className="help-card"><CircleHelp size={17} /><span>Double-entry,<br />without the mystery.</span></div>
          <div className="profile-row">
            <div className="avatar">{(email || "U").slice(0, 1).toUpperCase()}</div>
            <div className="profile-email">{email || "Your workspace"}</div>
            <button className="icon-button" title="Sign out" onClick={() => { logout(); navigate("/auth"); }}><LogOut size={17} /></button>
          </div>
        </div>
      </aside>
      <main className="main-content">
        <header className="page-header">
          <div>
            <div className="eyebrow"><span className="status-dot" /> LEDGER WORKSPACE</div>
            <h1>{title}</h1>
            <p>{subtitle}</p>
          </div>
          <div className="header-chip"><span className="online-dot" /> System operational</div>
        </header>
        <div className="page-content"><Outlet /></div>
      </main>
    </div>
  );
}
