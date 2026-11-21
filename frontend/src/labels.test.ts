import { describe, expect, it } from "vitest";
import { aiHeadline, statusLabel, typeLabel } from "./labels";

describe("labels", () => {
  it("names question states in Chinese", () => {
    expect(statusLabel("PENDING_CONFIRM")).toBe("待确认");
    expect(typeLabel("JUDGE")).toBe("判断");
  });

  it("does not call an unconfigured model successful", () => {
    expect(aiHeadline({ llmMode: "unconfigured", embeddingMode: "local-minilm", embeddingSemantic: true })).toBe("AI 未配置");
    expect(aiHeadline({ llmMode: "demo", embeddingMode: "demo", embeddingSemantic: false })).toBe("演示模式");
  });
});
