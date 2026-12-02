> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# Cost Intelligence

Your provider bill tells you **how many** tokens you spent. It doesn't tell you **what you spent them on**.

That gap matters more with coding agents than with any other LLM workload. A single Claude Code request carries a multi-thousand-token system prompt, tool schemas for every enabled MCP server, memory files, skill listings, subagent definitions, and the accumulated transcript, all before a single character the developer typed. A flat token count can't tell you that 70% of an expensive session was framework overhead, or that one MCP server nobody uses is on every request.

Cost Intelligence closes that gap. It captures every coding-agent API call on the wire, attributes the bytes to cost buckets, and gives you the per-user, per-session, per-repository view you need to actually act, plus the policy controls to act with.

> **Note**
>
> Cost Intelligence is an enterprise feature and requires workspace admin
> access. Talk to your Comet account team if you don't see it in your
> workspace.

> **Note**
>
> Here to **review** what your coding agents did, read the conversations, evaluate and share
> sessions, rather than reduce spend? That is Opik tracing, not Cost Intelligence. Go to
> [Observability for coding agents](../integrations/coding-agents.md) for the per-agent setup. The two
> run side by side.

## How it works

Each developer machine runs its own local `opik-cipx` daemon. The coding agent talks to it over the loopback interface, and the daemon forwards every call to the provider unchanged — there is no shared collector, and none of your traffic routes through Comet. What ships to your Opik workspace is a separate, asynchronous stream of metadata-only spans: token counts, costs, and structure, [never content](data-privacy-security.md). The diagram shows Claude Code on the plugin path, the most common setup; see [Installation](install/overview.md) for the other agents and rollout paths.

![Cost Intelligence architecture: a local opik-cipx daemon on each developer machine forwards Claude Code traffic unchanged to Anthropic and ships metadata-only spans to Opik](../_assets/images/abc59e069bb2-architecture.svg)

## What you get

#### Exact spend, not estimates

Token totals come straight from the provider's own `usage` payload, never
estimated, never re-tokenized.

#### Token-level attribution

Every call is split across \~20 cost buckets: system prompt, tools, MCP
servers, memory, skills, agents, thinking, tool I/O, user input.

#### Per-user visibility

A leaderboard of who is spending what, with session-level drilldown and
per-repository context.

#### Actionable savings

Priced recommendations that typically cut spend by **15% to 30%** without
reducing output quality, applied as policy in one click.

## Where your tokens actually go

Every Claude Code call is broken down into the things that drove it: the system prompt, tool schemas, MCP servers, memory files, skills, subagents, and somewhere in there, what your developer actually typed.

![Claude Code token spend broken down by cost bucket](../_assets/images/e9be5e6594e9-6873d02e067d5466ce678504dbbdc6a9b1cf3c95abb06c020aebd773364a7110.webp)

For most teams the surprise is the ratio. The prompt your developer wrote is a small fraction of what you paid for; the rest is framework overhead, much of it configuration nobody chose and nobody uses.

That is the whole point. Once you can see the drivers, you can remove the ones carrying no value. In practice that means **15% to 30% lower spend, with no change to what your developers can do**, because what gets cut is unused MCP servers, dead skills, and runaway tool output rather than the work itself.

#### Accurate by construction

Token counts come from the provider's own usage data, so what you see
reconciles with your bill.

#### Invisible to developers

No added latency, no workflow change, and if anything fails the agent
simply keeps working.

#### Private by default

Only counts and metadata leave the machine.
[Never prompt or response content.](data-privacy-security.md)

## Supported agents

| Agent           | Status    |
| --------------- | --------- |
| **Claude Code** | Supported |
| **Codex**       | Supported |
| **Cursor**      | Supported |

Deployments that front the provider with their own gateway (a corporate LLM gateway, LiteLLM, an AWS Bedrock access gateway) are supported by pointing the proxy's upstream at that gateway. See [Installation](install/overview.md).

## Where to go next

#### [Reduce coding agent spend](reduce-agent-spend.md)

The playbook: what to measure, where the waste hides, and which policies
actually move the number.

#### [Installation](install/overview.md)

Roll out to your fleet via managed settings, MDM, or the macOS app.