import { createContext, useContext, useMemo, useState } from "react";
import { setAccessToken } from "./api";

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [token, setToken] = useState(() => localStorage.getItem("ledger-token"));
  const [email, setEmail] = useState(() => localStorage.getItem("ledger-email") || "");

  const value = useMemo(
    () => ({
      token,
      email,
      authenticate(response) {
        localStorage.setItem("ledger-token", response.token);
        localStorage.setItem("ledger-email", response.email);
        setAccessToken(response.token);
        setToken(response.token);
        setEmail(response.email);
      },
      logout() {
        localStorage.removeItem("ledger-token");
        localStorage.removeItem("ledger-email");
        setAccessToken(null);
        setToken(null);
        setEmail("");
      },
    }),
    [token, email],
  );

  setAccessToken(token);
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  return useContext(AuthContext);
}
