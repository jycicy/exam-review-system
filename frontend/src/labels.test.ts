import { describe, expect, it } from "vitest";
import { aiHeadline, formatDateHeading, statusLabel, typeFullLabel, typeLabel } from "./labels";

describe("labels", () => {
  it("names question states in Chinese", () => {
    expect(statusLabel("PENDING_CONFIRM")).toBe("待确认");
    expect(statusLabel("ARCHIVED")).toBe("已归档");
    expect(statusLabel("ACTIVE")).toBe("进行中");
    expect(typeLabel("JUDGE")).toBe("判断");
    expect(typeFullLabel("SINGLE")).toBe("单选题");
    expect(typeFullLabel("MULTIPLE")).toBe("多选题");
    expect(typeFullLabel("JUDGE")).toBe("判断题");
  });

  it("formats a local date heading", () => {
    expect(formatDateHeading(new Date("2026-11-29T00:00:00+08:00"), "Asia/Shanghai")).toBe("11月29日 · 星期日");
  });

  it("does not call an unconfigured model successful", () => {
    expect(aiHeadline({ llmMode: "unconfigured", embeddingMode: "local-minilm", embeddingSemantic: true })).toBe("AI 未配置");
    expect(aiHeadline({ llmMode: "demo", embeddingMode: "demo", embeddingSemantic: false })).toBe("演示模式");
  });
});
