export function parseRupeesToPaise(value) {
  const normalized = value.trim();
  if (!/^\d+(?:\.\d{1,2})?$/.test(normalized)) {
    throw new Error("Enter a positive amount with up to two decimal places.");
  }
  const [rupees, fraction = ""] = normalized.split(".");
  const paise = BigInt(rupees) * 100n + BigInt(fraction.padEnd(2, "0"));
  if (paise <= 0n || paise > BigInt(Number.MAX_SAFE_INTEGER)) {
    throw new Error("Amount is outside the supported range.");
  }
  return Number(paise);
}

export function formatPaise(value) {
  const paise = BigInt(value || 0);
  const rupees = new Intl.NumberFormat("en-IN").format(paise / 100n);
  return `₹${rupees}.${String(paise % 100n).padStart(2, "0")}`;
}
