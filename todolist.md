# Acquisition Decision Service TODO List

> 目标：完成下面所有任务后，当前项目应能满足 `docs/superpowers/specs/2026-04-17-ai-acquisition-decision-system-design.md` 中定义的 V1 需求与核心架构原则；未来范围（如增量实验、深度创意生成、第三方聚合器深度接入）仅保留扩展位，不作为本清单的完成条件。

## 当前实现结论

### 已经具备的基础能力
- 已有 Spring Boot + Flyway + MySQL 的可运行骨架，核心实体、仓储、定时任务、基础 API 和测试框架齐全。
- 已有四类渠道接入骨架：Google、Meta、Apple Search Ads、Google Play，入口在 `src/main/java/com/company/acquisition/service/IngestionService.java`。
- 已有漏斗事件、归因桥、信号、推荐、异常告警、反馈记录的基础数据模型与持久化表结构。
- 已有每日推荐、小时级异常扫描、反馈提交、健康检查、汇总报表等最小闭环。
- `mvn test` 当前通过（72 个测试）。

### 当前离需求定义仍有明显差距的地方
- 目前的“数据闭环”是可跑通的 demo 版，不是“面向业务决策”的 V1 版。
- 许多核心能力仍然依赖默认样例数据、固定阈值、简化字段或弱解释逻辑。
- “双重真相（平台真相 / 业务真相）”“阶段式优化”“关键词资产库”“竞争与趋势监控”“约束治理”“可解释推荐包”都只实现了很薄的一层。
- 设计文档要求的是“跨 Web / App 的 AI 决策助手”，当前实现更接近“单关键词维度的规则演示系统”。

## 完成标准
- 以下 `P0` 与 `P1` 任务全部完成并验收通过，才可认为项目基本符合当前需求定义。
- `P2` 为增强项，不阻塞 V1 验收，但建议在 P0/P1 收尾时一起规划。

---

## P0：必须补齐，否则不能认为符合需求定义

### 1. 渠道采集模型补全，摆脱 demo 级 ingestion
- [x] 扩展 `AcquisitionTouchpoint` 与接入归一化逻辑，补齐设计文档要求的最小字段：`creative_id`、`device/platform`、`geography`、`referrer / attribution token` 等。
- [x] 为四个渠道分别定义字段映射规范，避免 `IngestionService` 继续只依赖统一的极简字段集合。
- [x] 为接入数据增加幂等策略与去重策略，避免定时任务重复入库造成 touchpoint 污染。
- [x] 增加 ingestion 失败、空数据、字段缺失、时间格式异常的校验与作业状态记录。
- [x] 为渠道采集增加“原始平台指标”入库能力，而不是在 `BuildSignalsJob` 中统一写死 `spend=0`、`impressions=touchpoints`、`clicks=touchpoints`。

当前实现说明：
- `src/main/java/com/company/acquisition/service/IngestionService.java` 目前只保存 channel / campaign / ad_group / keyword / click_identifier / user_id / application_id / touch_time 等极少数字段。
- `src/main/java/com/company/acquisition/domain/acquisition/AcquisitionTouchpoint.java` 还不满足设计文档中的最小触点对象定义。

### 2. 内部业务漏斗接入从“默认快照”升级为真实业务事件流水
- [x] 将 `FunnelEventIngestionService` 从 `ingestDefaultSnapshot()` 的演示方式升级为可接收真实注册、申请、审批、放款事件的 ingestion 流程。
- [x] 明确并实现 registration / application submitted / approval passed / approval rejected / funding disbursed 等标准事件枚举与字段规范。
- [x] 补充业务属性字段或 payload 结构，确保漏斗事件不仅能记录发生，还能支持质量判断。
- [x] 增加按时间窗口增量拉取/写入能力，避免每次只写一组默认样例。
- [x] 增加查询能力，能直接回答“某个 user/application/loan 在什么时间经历了哪些业务事件”。

当前实现说明：
- `src/main/java/com/company/acquisition/service/FunnelEventIngestionService.java` 现在仅写入一组硬编码默认事件。
- `src/main/java/com/company/acquisition/repository/FunnelEventRepository.java` 查询能力也远不足以支撑后续归因、分析与报告。

### 3. 双重归因桥补全，支持 platform truth / business truth 并显式处理冲突
- [x] 重构归因逻辑，支持按 `click_identifier`、`user_id`、`application_id`、`loan_id` 等多键匹配，而不是只按 `application_id` / `user_id` 找第一条事件。
- [x] 归因桥应明确区分 platform attribution 与 internal attribution，而不是当前两份 JSON 里基本写入同一套触点信息。
- [x] 为归因结果增加冲突标签：`platform_strong_business_strong`、`platform_strong_business_weak`、`platform_weak_business_strong`、`platform_weak_business_weak`。
- [x] 增加归因时序规则，保证触点发生时间早于漏斗转化时间，避免错误串联。
- [x] 增加同一用户多触点、多申请、多 loan 的归因测试，覆盖晚到事件与部分 ID 缺失场景。
- [x] 增加归因桥查询与分析能力，支持回溯到 channel / campaign / ad group / keyword。

当前实现说明：
- `src/main/java/com/company/acquisition/service/AttributionService.java` 目前只做最简单的事件匹配。
- `src/main/java/com/company/acquisition/domain/acquisition/AttributionBridge.java` 已有双 JSON 字段，但业务语义尚未真正建立。

### 4. 关键词资产库补全，真正落地 keyword master
- [x] 扩展 `KeywordMaster` 字段，补齐设计文档中的 `normalized_keyword`、`raw_keyword_text`、`intent_type`、`theme/cluster`、`channel_applicability`、`status` 等核心属性。
- [x] 建立关键词标准化、去重、归组、意图分类流程，而不是当前只在 `SignalService.normalizeKeyword()` 里做字符串 lower-case。
- [x] 建立品牌词、防御词、竞品词、通用高意图词、探索长尾词等关键词分类规则。
- [x] 建立 watchlist / priority / experimental / negative candidate 状态管理。
- [x] 让推荐、约束、异常检测都直接消费 keyword master 的分类与状态，而不是临时拼装 keyword class。

当前实现说明：
- `src/main/java/com/company/acquisition/domain/signals/KeywordMaster.java` 目前只有 `keywordId`、`keywordText`、`channel`、`intentCategory` 等极简字段。
- `src/main/java/com/company/acquisition/service/SampleDataSeeder.java` 仍在用极少量样例关键词做演示。

### 5. 信号层升级：补齐趋势、竞价环境、竞品变化、漏斗质量信号
- [x] 重构 `SignalService`，让市场信号来自真实入库数据，而不是按 touchpoint 数量生成伪 history。
- [x] 补齐并持久化以下信号族：`keyword_trend_signal`、`auction_signal`、`competitor_signal`，必要时预留 `aggregator_signal` 扩展位。
- [x] 增加阶段质量信号：registration、application、approval、funding 四层的转化表现与质量分层。
- [ ] 增加 cost pressure、share opportunity、demand trajectory、channel fit 等决策所需信号。
- [ ] 支持同一关键词跨渠道对比，识别“一个渠道过热、另一个渠道仍有空间”的场景。
- [ ] 为信号计算增加时间窗口与快照版本概念，避免所有信号都只看“今天 + 当前全表”。

当前实现说明：
- `src/main/java/com/company/acquisition/service/SignalService.java` 目前只生成关键词趋势方向和 attributed funding count。
- `src/main/java/com/company/acquisition/jobs/BuildSignalsJob.java` 当前把 `spend` 固定为 0，`impressions/clicks` 直接等于 touchpoints 数。

### 6. 评分层升级：从简化 rule-based demo 升级为阶段式、可调权重、显式约束的决策评分
- [ ] 将 `ScoringService` 改造成可配置评分体系，明确区分 funnel quality、competitive opportunity、channel fit 等维度评分。
- [ ] 支持注册、申请、审批、放款四阶段分值与权重独立配置，并保留未来校准能力。
- [ ] 增加竞价与成本维度评分：cost inflation、auction pressure、competitive intensity、whitespace。
- [ ] 将约束治理从硬编码 Map 改为显式策略对象或配置模型，便于解释、审计与测试。
- [ ] 为被 guardrail 阻断的推荐记录具体阻断原因，而不是仅返回 `eligible=false`。
- [ ] 将品牌词、防御词、竞品词、实验词的处理规则正式化，避免当前仅覆盖 competitor / brand 的部分逻辑。

当前实现说明：
- `src/main/java/com/company/acquisition/service/ScoringService.java` 目前只有一个简化加权公式。
- 预算与 CPA 判断仍依赖 `RecommendationService` 中写死的默认数值，不是真实业务约束。

### 7. 约束治理落地：CPA、日预算、月预算、关键词规则都必须来自真实治理层
- [ ] 建立预算与治理配置模型，能够维护 channel / campaign / keyword class 级别的预算与规则。
- [ ] 让 daily budget cap、monthly budget cap、CPA ceiling 来自配置/存储，而不是代码中写死常量。
- [ ] 增加品牌、防御、竞品等关键词的特殊规则，包括是否允许扩量、是否允许 aggressive bid、是否只能 watch。
- [ ] 在推荐输出中显式展示哪些 guardrail 通过、哪些 guardrail 阻断。
- [ ] 在异常检测与报告中暴露预算消耗与 CPA 合规情况。

当前实现说明：
- `src/main/java/com/company/acquisition/service/RecommendationService.java` 里存在 `4000 / 10000 / 50000` 等硬编码阈值。
- 当前没有独立的治理层、预算模型或策略仓储。

### 8. Web / App 双决策线真正分离，不能只靠不同阈值冒充 channel-specific logic
- [ ] 将决策逻辑拆成 Web decision line（Google / Meta）与 App decision line（ASA / Google Play）的独立策略实现。
- [ ] 对 Web 与 App 分别定义可执行动作集合、推荐区间、证据要求和风险判断。
- [ ] 增加“同一关键词跨 Web 与 App 得出不同建议”的 explainable 输出，而不是仅阈值略有区别。
- [ ] 为 Meta 与 Google 的策略差异建立明确业务规则，而不是只改 bid multiplier。

当前实现说明：
- `src/main/java/com/company/acquisition/service/RecommendationService.java` 目前只是在 `resolveActionType()` 中设置不同阈值与简单区间。

### 9. 推荐引擎升级：从单条 keyword recommendation 升级为“每日推荐包”
- [ ] 输出应包含今日优先动作、关键词机会列表、建议 bid range、推荐原因、风险说明、do-not-act 建议。
- [ ] 推荐对象需要保留 scope 语义（channel / campaign / ad group / keyword / keyword cluster），不能只停留在 keyword 级别。
- [ ] 增加行动类型覆盖：`raise_bid`、`lower_bid`、`watch_only`、`expand_keywords`、`create_new_keyword_group`、`add_negatives`、`shift_budget`、`request_creative_support`。
- [ ] 增加 evidence snapshot 的结构化定义，避免当前 payload 结构过于松散。
- [ ] 增加 recommendation package 查询 API，而不是只有分页列举某天的 recommendation rows。
- [ ] 增加“拒绝行动/暂不行动”的结构化输出，满足设计文档对风险和保守建议的要求。

当前实现说明：
- `src/main/java/com/company/acquisition/service/RecommendationService.java` 当前只生成单条 recommendation result。
- `src/main/java/com/company/acquisition/api/RecommendationController.java` 目前仅支持 recommendation list 与 feedback，未形成“每日决策包”。

### 10. 反馈学习闭环补全，记录执行与结果，而不是只记录 review decision
- [ ] 扩展 `RecommendationFeedback`，补齐 acceptance/rejection、executor、execution time、actual change made、post-effect observation window。
- [ ] 增加 recommendation 执行状态机：generated -> reviewed -> accepted/rejected -> executed -> observed -> closed。
- [ ] 增加执行后效果回填能力，将反馈结果与后续 funnel / CPA 表现关联起来。
- [ ] 在报告层输出 acceptance rate、rejection reasons、post-effect 观察。
- [ ] 为后续规则调优与权重校准沉淀可用训练数据结构。

当前实现说明：
- `src/main/java/com/company/acquisition/domain/recommendations/RecommendationFeedback.java` 只记录 reviewer、decision、feedback_json、reviewed_at。
- `Recommendation` 也没有完整生命周期与执行结果字段。

### 11. 小时级异常告警补全，覆盖设计文档要求的“快变信号”监控
- [ ] 在现有 CPA spike / conversion drop 之外，增加 hot keyword emergence、异常 cost shift、share drop、competitor move、ingestion missing/stale 等异常类型。
- [ ] 为异常增加抑制/去重/冷却窗口策略，避免每小时重复打同一条告警。
- [ ] 增加“轻量建议”输出，让小时引擎不仅会报警，还能产出 watch / investigate 建议。
- [ ] 区分告警严重度、处理状态、归属对象、建议动作。
- [ ] 增加异常趋势追踪与关闭机制。

当前实现说明：
- `src/main/java/com/company/acquisition/service/AnomalyDetectionService.java` 目前只有 `missing_market_signals`、`cpa_spike`、`conversion_drop` 三类简单告警。

### 12. 报表与分析输出补全，支持业务使用与验收
- [ ] 新增推荐效果分析视图，体现 platform truth 与 business truth 的并行观察。
- [ ] 输出 registration / application / approval / funding / CPA 等关键指标汇总，而不是当前只统计 recommendation / anomaly / job run 数量。
- [ ] 输出冲突归因分布、关键词类别表现、渠道表现对比、预算使用情况。
- [ ] 增加“推荐为何产生 / 为何被阻断 / 为何被拒绝”的分析接口。

当前实现说明：
- `src/main/java/com/company/acquisition/api/ReportController.java` 现在只返回计数级 summary，远不足以支撑 AI 决策助手的业务 review。

---

## P1：强烈建议在 V1 一起完成，否则“符合需求”会比较勉强

### 13. 引入真实配置与策略管理，而不是继续把业务常量写死在代码里
- [ ] 增加配置对象/配置表，统一管理预算、CPA、关键词类策略、告警阈值、渠道策略开关。
- [ ] 为策略变更保留审计信息与生效时间，避免不同环境逻辑漂移。
- [ ] 在 README 中明确本地、测试、生产的配置加载方式。

### 14. 完善 API 查询能力，支撑人工 review 工作流
- [ ] 推荐列表增加按 scope、keyword class、risk level、guardrail status、date range 查询。
- [ ] 增加 recommendation detail API，返回完整 reason codes、evidence snapshot、risk notes、guardrail results、feedback timeline。
- [ ] 增加 attribution drill-down API，允许从 recommendation 追到具体 touchpoint / funnel / bridge 证据。
- [ ] 增加 anomaly detail / acknowledge / close API。

### 15. 增加真正的端到端集成测试与验收样例
- [ ] 补一套以“渠道触点 -> 漏斗事件 -> 归因 -> 信号 -> 推荐 -> 反馈 -> 报表”为主线的真实验收 fixture。
- [ ] 增加多渠道、多关键词、同用户多申请、多 loan、多触点竞争归因的复杂场景测试。
- [ ] 增加 guardrail、异常检测、channel-specific strategy、feedback learning 的集成测试。
- [ ] 增加与 Flyway/MySQL 的最小真实集成验证，而不是大部分依赖 mock。

### 16. 作业运维能力补强
- [ ] 为所有 job 增加失败捕获、失败详情、处理数量、输入时间窗口、耗时等完整 job run 信息。
- [ ] 增加作业重复执行保护与幂等性设计。
- [ ] 增加“最近一次各类任务是否成功”的运维视图与 API。

### 17. 文档补全，确保需求、实现、运行方式一致
- [ ] 更新 `README.md`，说明真实数据输入契约、样例 fixture、各 job 含义、关键 API、验收步骤。
- [ ] 增加一份“需求到代码映射表”，列出设计文档每个 in-scope 条目对应的模块与测试。
- [ ] 明确哪些功能是 V1 已覆盖、哪些是扩展位、哪些暂不做，避免后续再次混淆范围。

---

## P2：增强项，不阻塞 V1，但建议预留

### 18. 未来扩展位准备
- [ ] 为 aggregator_signal、third-party aggregator source、incrementality experiment label 保留数据结构扩展位。
- [ ] 在触点、漏斗、信号、推荐对象中增加 region / time-slice / experiment label 等未来可比较维度。
- [ ] 为更强预测模型与权重校准保留训练样本导出能力。

### 19. 分析师可视化层
- [ ] 增加 dashboard 或导出视图，支持查看关键词机会、异常、推荐接受情况、渠道表现。
- [ ] 提供按天 / 周的 review 视角，为后续 weekly engine 做准备。

### 20. 周级策略引擎
- [ ] 增加 weekly engine，输出主题扩展/收缩、渠道优先级调整、关键词结构调整建议。
- [ ] 将周级策略 review 与日级推荐、小时级告警形成清晰分层。

---

## 建议执行顺序

1. 先完成数据基础：任务 1、2、3、4。
2. 再完成智能层：任务 5、6、7、8、9。
3. 然后补闭环与运营：任务 10、11、12、14、15、16。
4. 最后统一清理文档与扩展位：任务 13、17、18、19、20。

## 建议验收口径
- 渠道数据、漏斗数据、归因桥、信号、推荐、反馈、异常都能基于真实输入样例端到端跑通。
- 推荐输出能够同时体现 platform truth 与 business truth，并能解释冲突。
- Web / App 两条决策线有清晰差异化策略。
- 推荐能显式说明机会、证据、风险、约束通过/阻断原因。
- 人工 review 与执行后的效果观察可以闭环记录。
- README、测试、接口、数据库结构与设计文档保持一致。
