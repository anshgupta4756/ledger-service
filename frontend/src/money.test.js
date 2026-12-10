import { describe, expect, it } from "vitest";
import { formatPaise, parseRupeesToPaise } from "./money";

describe("rupee formatting and parsing", () => {
  it("uses Indian grouping and exact paise", () => {
    expect(formatPaise(12500000)).toBe("₹1,25,000.00");
    expect(parseRupeesToPaise("125000.5")).toBe(12500050);
  });

  it("rejects malformed or inexact amounts", () => {
    expect(() => parseRupeesToPaise("1.234")).toThrow();
    expect(() => parseRupeesToPaise("0")).toThrow();
  });
});
