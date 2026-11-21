export const sceneFallback = "未选择场景";

export function statusLabel(status: string): string {
  const map: Record<string, string> = {
    PARSING: "解析中",
    PENDING_CONFIRM: "待确认",
    CONFIRMED: "已确认",
    MASTERED: "已掌握",
    UPLOADED: "待索引",
    INDEXING: "索引中",
    INDEXED: "已索引",
    FAILED: "失败",
    DELETING: "删除中",
    DELETED: "已删除",
    PENDING: "排队",
    RUNNING: "执行中",
    SUCCEEDED: "完成"
  };
  return map[status] || status;
}

export function typeLabel(type: string): string {
  if (type === "SINGLE") return "单选";
  if (type === "MULTIPLE") return "多选";
  if (type === "JUDGE") return "判断";
  return type;
}

export function aiHeadline(status: { llmMode?: string; embeddingMode?: string; embeddingSemantic?: boolean } | null): string {
  if (!status) return "正在检查智能服务";
  if (status.llmMode === "demo" || status.embeddingMode === "demo") return "演示模式";
  if (status.llmMode === "real" && status.embeddingSemantic) return "真实模型已配置";
  if (status.llmMode === "unconfigured" || status.llmMode === "unknown") return "AI 未配置";
  return "智能服务状态";
}

export function emptyOptions(type: string) {
  if (type === "JUDGE") return [{ key: "T", text: "正确" }, { key: "F", text: "错误" }];
  return [{ key: "A", text: "" }, { key: "B", text: "" }, { key: "C", text: "" }, { key: "D", text: "" }];
}
