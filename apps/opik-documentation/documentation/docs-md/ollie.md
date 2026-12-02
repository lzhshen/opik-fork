> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# Ollie

With **Ollie** and `opik connect`, Opik becomes the place you actually fix it. Opik is no longer just a place to watch what your agent did. Ask a question about any trace, let Ollie read your code, have it edit the file, rerun your agent, and verify the fix with a test suite — all without leaving the browser.

![](_assets/images/e8428d855197-1d4a44055acb6ac2a29483a6c04a5cbee1cf77c43f6e01928e55796d1c9e0b98.webp)

## Meet Ollie

Ollie is a conversational AI assistant built into Opik. It lives next to every trace, dataset, experiment, and prompt you've logged — and when you pair your local project with `opik connect`, Ollie can also read your source files, run your agent, and propose code changes. One assistant, full context: your data on one side, your code on the other.

## What Ollie can do

#### Investigate any trace

Ollie reads full span trees, identifies root causes, and compares failing
runs to successful ones. Ask *"why did the final answer ignore the context?"*
and get a grounded answer, not a guess.

#### Connect to your code

Pair your local project with `opik connect` and Ollie gains the ability to
read your source files, propose edits (with your approval), and rerun your
agent with the changes in place.

#### Close the loop

Every fix becomes a test. Ollie can add a failing trace to a test suite,
then trigger the suite against your updated agent to confirm the regression
is gone.

#### Works across your workspace

Traces, threads, datasets, experiments, prompts — Ollie queries across all
of them in a single conversation. No tab-switching, no manual stitching.

## From debugging to improvement

The real workflow — and the reason Ollie exists — is the full loop from *"something looks wrong"* to *"it's fixed and it won't regress."* Here's what that looks like in Opik:

### Spot a failing trace

Start where every debugging session starts: a trace that looks wrong. Filter by error status, low feedback score, or latency spike.

### Ask Ollie what went wrong

Open Ollie from the trace view. Describe what looks off — *"the model ignored the retrieved context"*, *"the tool call returned empty"* — and Ollie walks the span tree to find the cause.

![](_assets/images/318813792a46-cc6e36d7e4c5c970af552a48767c8d9f24ea0559095b6899fe8f9d3c1c72ca8f.webp)

### Let Ollie read your code

Once Ollie identifies *where* the bug lives, it asks to read the relevant source file. With `opik connect` running on your machine, it has secure access to the files in your project — and shows you exactly what it's looking at.

### Approve the fix

Ollie proposes a change. You see the diff, approve it, and the file is updated on your machine. Nothing happens without your click.

![](_assets/images/037171ee6ef7-2692e7aa086d5961b10c3182c64eb4e1158550828b201e025c059da52dde6f87.webp)

### Rerun the agent from Opik

With the fix applied locally, Ollie reruns your agent through `opik connect` using the same inputs from the original failing trace. The new trace streams back into Opik in real time.

### Verify with a test suite

Ask Ollie to add the original trace to a test suite as a regression case, then run the suite against the updated agent. You get a pass/fail summary — and a test that will catch the bug if it ever comes back.

![](_assets/images/c7b148db29d6-5257da8decefa09cd73ff47ae9fdf21836e406355bc48a972099dbc230ab0417.webp)

## Get started with Ollie

### Run `opik connect` in your agent folder

From the root of your agent project, run:

```bash wordWrap
opik connect --project <project-name>
```

That's it. `opik connect` pairs your local project with Opik, and Ollie takes care of the rest — discovering your entrypoints, running your agent, and proposing code changes.

### Chat with Ollie

Open Ollie from anywhere in the Opik UI and start asking. Traces, code, reruns, evaluations — it's all one conversation from here.

> **Tip**
>
> `opik connect` is opt-in and scoped to the session it's launched in. Ollie
> can only read and edit files in the project you connect, and every write
> operation requires your explicit approval.

## Next steps

#### [Debugging agents with Ollie](observability/debug_agents.md)

The tactical guide to the debug-fix-verify loop, with example prompts.

#### [Agent playground](observability/agent_sandbox.md)

Everything about `opik connect` — how it discovers and runs your agent.

#### [Test suites](evaluation/overview.md)

Build the regression net Ollie will populate for you.

#### [MCP server](prompt_engineering/mcp-server.md)

The same loop from your own editor: connect your AI coding assistant to Opik.