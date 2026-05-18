# Smart-app schema

## Page kinds
- entities/ — people, places, organizations, tools, products
- concepts/ — topics, ideas, recurring themes
- daily/    — per-day journal pages (filename YYYY-MM-DD.md)
- tasks/    — local task store (managed by the Executor, not the Compiler)

## Frontmatter (YAML, between two `---` lines, at the top of every page)
- entities: { kind: "entity", aliases: [..], first_seen: <iso>, last_updated: <iso> }
- concepts: { kind: "concept", aliases: [..], first_seen: <iso>, last_updated: <iso> }
- daily:    { kind: "daily", date: YYYY-MM-DD }

## Body conventions
- Use H2 for top-level sections.
- Link with [[page-name]] (the slug, without `.md`).
- Daily pages contain one section per kind (Notes / Facts / Events / Tasks).
- Bullet lists for atomic claims; prose paragraphs for synthesis.
