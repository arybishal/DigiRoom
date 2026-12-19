# Change #18 — Marketing, Social, Job & Productivity tools (35)

White/black minimal, existing primitives. Every tile is in `ToolRegistry`
(search, long-press pin, header heart, Home favourites — one `pinnedTools`
list) and routes through `Sub.ExtraTool(toolId)`. AI tools use the user's
default provider/model/key (`rememberAiRunner`, honest no-key card);
calculators/planners are fully on-device. Templates/samples fill editable
fields where relevant; AI outputs save to `AppData.savedSnippets`.

No duplicates: **UTM Campaign Manager** extends UTM + QR (bulk source×medium
matrix into the same `utmLinks` list, grouped by campaign), **Repost
Reminder** is a reshare tracker (Repurpose converts formats), **Best Time
Planner** is a dated weekly planning view on Calendar's `bestTimes()`
guidance (can push slots into the Calendar queue), calculators reuse
`fmtNum`/`parseMoney`-style parsing/`slugify`.

## Marketing (10)
Funnel Builder (stage conversion, weakest step, revenue/visitor, visitors
for target + AI plan), Ad Budget Planner (channel split, daily, estimated
clicks/leads/sales/ROAS/CPA), ROAS/CPA Calculator (CPC/CPM/CTR/CVR,
break-even ROAS at margin), Audience Persona Builder (AI), Content Pillar
Planner (AI + 4-week rotation), A/B Test Tracker (persisted, two-proportion
z-test confidence + sample-size guidance), Email Subject Tester (local
scoring + AI variants), UTM Campaign Manager, Review Reply Generator (AI),
Offer/Pricing Page Generator (AI).

## Social Media (10)
Carousel Maker (text → designed slides, 5 styles, AI topic→slides, export
1080×1350 PNGs), Reel Cover Maker (1080×1920 PNG, AI titles), Bio Generator
(AI, platform lengths), First Comment Generator (AI), Content Repost
Reminder (persisted, 30/60/90/180-day), Engagement Calculator (by
followers/reach + rating), Best Time Planner, Story Idea Generator (AI),
Giveaway Picker (dedupe/exclude/tickets, seeded reproducible draw, winners +
backups, announcement), Link-in-Bio Page Maker (white/black HTML export).

## Job (10)
JD Matcher deep (saved CV or paste vs JD: keywords, must-haves, seniority,
years + AI tailoring that never invents), Portfolio Page Maker (fill from
CV, HTML export), Reference Letter (AI), Thank-you Email (AI), Follow-up
Email (AI), Skill Gap Planner (local coverage/plan + AI), Salary Slip
Analyzer (earnings/deductions split, net check, flags), Experience Letter
(AI), Internship Application (AI), Remote Job Toolkit (timezone conversion,
9–5 overlap, world clock).

## Productivity (5, new category)
Meeting Notes to Tasks (local extraction of TODO/`- [ ]`/`Name:` items +
decisions, persisted task list, AI summary), Decision Maker (weighted
scoring + random pick), Habit Tracker (persisted, streaks, week target,
7-day dots), Expense Tracker (persisted, month/category totals), Pomodoro
Timer (focus/break/long, presets, lifetime sessions/minutes persisted).

## Persistence
New `AppData` fields, all defaulted (old backups decode): `abTests`,
`repostReminders`, `habits`, `expenses`, `meetingTasks`,
`pomodoroSessions`, `pomodoroMinutes`. Backup schema 10.

## Tests
`Change18Test` — registry (35 tools, categories, heart mapping, no
duplicates), funnel/budget/ROAS/A-B/subject/UTM/engagement/carousel/
best-time/repost/giveaway (seeded)/HTML escaping/JD/skill-gap/salary-slip/
timezone/meeting/decision/habit/expense/pomodoro math, prompts+samples,
backup round-trip + old-backup defaults. Not built in this change (per
instruction) — run unit tests + assemble in the release step.
