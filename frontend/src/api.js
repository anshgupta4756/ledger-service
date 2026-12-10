import axios from "axios";

let accessToken = localStorage.getItem("ledger-token");

export const api = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || "http://localhost:8080",
  headers: { "Content-Type": "application/json" },
});

export function setAccessToken(token) {
  accessToken = token;
}

api.interceptors.request.use((config) => {
  if (accessToken) config.headers.Authorization = `Bearer ${accessToken}`;
  return config;
});

export function errorMessage(error) {
  return error.response?.data?.message || error.message || "Something went wrong.";
}
