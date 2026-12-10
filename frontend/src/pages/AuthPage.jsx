import { useState } from "react";
import { ArrowRight, ShieldCheck, WalletCards } from "lucide-react";
import { Link, useNavigate } from "react-router-dom";
import { api, errorMessage } from "../api";
import { useAuth } from "../auth";
import { useToast } from "../toast";
import LoadingButton from "../components/LoadingButton";

export default function AuthPage() {
  const [mode, setMode] = useState("login");
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [loading, setLoading] = useState(false);
  const { authenticate } = useAuth();
  const { notify } = useToast();
  const navigate = useNavigate();

  async function submit(event) {
    event.preventDefault();
    setLoading(true);
    try {
      const { data } = await api.post(`/auth/${mode === "login" ? "login" : "register"}`, { email, password });
      authenticate(data);
      notify(mode === "login" ? "Welcome back." : "Your account is ready.");
      navigate("/");
    } catch (error) {
      notify(errorMessage(error), "error");
    } finally {
      setLoading(false);
    }
  }

  return (
    <main className="auth-page">
      <section className="auth-story">
        <Link className="brand auth-brand" to="/auth"><span className="brand-mark"><WalletCards size={21} /></span><span>ledger<span className="brand-dot">.</span></span></Link>
        <div className="story-copy">
          <div className="eyebrow"><span className="status-dot" /> YOUR MONEY, IN BALANCE</div>
          <h1>Clarity in every<br /><em>transaction.</em></h1>
          <p>One calm place to see your accounts, move money, and trust every number.</p>
        </div>
        <div className="story-foot"><ShieldCheck size={17} /> Double-entry by design <span>·</span> Idempotent by default</div>
      </section>
      <section className="auth-panel">
        <div className="auth-card">
          <div className="auth-tabs">
            <button className={mode === "login" ? "selected" : ""} onClick={() => setMode("login")}>Sign in</button>
            <button className={mode === "register" ? "selected" : ""} onClick={() => setMode("register")}>Create account</button>
          </div>
          <h2>{mode === "login" ? "Welcome back" : "Start with a clean ledger"}</h2>
          <p className="muted">{mode === "login" ? "Enter your details to continue." : "Create a secure account in a few seconds."}</p>
          <form onSubmit={submit} className="form-stack">
            <label>Email address<input type="email" autoComplete="email" required maxLength={254} placeholder="you@company.com" value={email} onChange={(event) => setEmail(event.target.value)} /></label>
            <label>Password<input type="password" autoComplete={mode === "login" ? "current-password" : "new-password"} required minLength={8} maxLength={72} placeholder="At least 8 characters" value={password} onChange={(event) => setPassword(event.target.value)} /></label>
            <LoadingButton className="button-primary auth-submit" loading={loading}>{mode === "login" ? "Sign in" : "Create account"} <ArrowRight size={17} /></LoadingButton>
          </form>
          <div className="auth-footnote"><ShieldCheck size={15} /> Your password is encrypted before it is stored.</div>
        </div>
      </section>
    </main>
  );
}
