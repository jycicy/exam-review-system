# 实现偏差

附件文件始终没有挂载，不能把 `docs/development-spec.md` 称为原文副本。下面对照的是后续消息里直接给出的原文约束。表名保持现有实现，避免无意义重命名。

## 21 张原表的映射

| 原文表 | 当前实现 | 说明 |
| --- | --- | --- |
| sys_user | users | 字段等价，含角色、时区、口令哈希 |
| auth_session | refresh_tokens + access_denylist | 刷新令牌与访问令牌吊销拆开，没有单独的登录设备表 |
| learning_scene | learning_scenes | 名称不同 |
| knowledge_point | knowledge_points | 名称不同 |
| question_bank | bank_questions + bank_question_knowledge | 题库与知识点关联拆表 |
| question | questions | 当前题面 |
| question_version | question_versions | V3 新增。作答记录绑定版本，之后编辑不改历史 |
| question_knowledge | question_knowledge | 已有 |
| attachment | question_attachments | 名称不同，按用户隔离 |
| review_plan | review_schedules | 含 I、E（千分）、S、L、cycle、due_at |
| practice_session | practice_sessions | V3 新增。固定学习日和时区，次日零点失效 |
| practice_item | review_attempts 的提交内容 | 没有单独的练习项表，作答行同时记下选项、自评和提示 |
| review_record | review_attempts | 名称不同 |
| knowledge_document | kb_documents | 名称不同 |
| knowledge_chunk | kb_chunks | 名称不同，并有 explanation_citations 指向切片 |
| async_task | parse_tasks + index_tasks | 解析和索引分开 |
| ai_call_log | 无独立表 | 调用结果落在 ai_explanations 和任务错误信息里，没有逐次请求日志 |
| question_explanation | ai_explanations + explanation_citations | 讲解和引用拆开 |
| notification | notifications | 名称不同 |
| audit_log | audit_logs | 名称不同 |
| idempotency_record | review_attempts.uk_attempt_idem + body_hash | 没有通用幂等表。同一键不同内容返回 409，同一题同一学习日另有唯一约束 |

## 行为差异

1. 时区在注册时写入，之后接口拒绝修改。原文允许延迟到下一学习日再生效；一期固定时区，界面写明不可改。
2. 归档条件按 SR_RULE_V1 自动生效，也会拒绝未达标的手工归档。恢复不重置 L。
3. 知识文档接受 txt、md，以及最多 5MB、20 页、能抽出文字的 PDF。扫描版会明确拒绝。没有单独的解析超时线程，页数和大小是上限。
4. 没有生成模型密钥。截图解析不会成功，界面标明 AI 未配置。检索命中时是原文摘录，不称作生成讲解。真实视觉调用待配置密钥后再测。
5. Docker 在本机不可用，Compose 未启动。
6. 嵌入默认是本地 all-MiniLM-L6-v2，偏英文。中文语义检索需要兼容嵌入接口。
