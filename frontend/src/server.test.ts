import { describe, expect, it } from "vitest";
import { isLoopbackHost, normalizeServerUrl } from "./server";

describe("server url", () => {
  it("accepts an origin and drops a trailing slash", () => {
    expect(normalizeServerUrl("http://192.168.1.8:43121/")).toBe("http://192.168.1.8:43121");
    expect(normalizeServerUrl("https://review.example.edu")).toBe("https://review.example.edu");
  });

  it("rejects paths, credentials, and non-http schemes", () => {
    expect(() => normalizeServerUrl("ftp://example.com")).toThrow(/http/);
    expect(() => normalizeServerUrl("http://user:pass@10.0.0.2:43121")).toThrow(/口令/);
    expect(() => normalizeServerUrl("http://10.0.0.2:43121/api")).toThrow(/路径/);
    expect(() => normalizeServerUrl("not a url")).toThrow(/地址/);
  });

  it("recognizes emulator and phone loopback hosts", () => {
    expect(isLoopbackHost("10.0.2.2")).toBe(true);
    expect(isLoopbackHost("127.0.0.1")).toBe(true);
    expect(isLoopbackHost("192.168.1.8")).toBe(false);
  });
});
