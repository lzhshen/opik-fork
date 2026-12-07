> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# Development Overview

Opik provides a complete workflow for developing your agent: manage your prompt and model configuration with version control, test changes in the Agent Playground with full tracing, and deploy new versions directly from the UI.

## Manage your prompts and agent configuration

Define your agent's system prompt, model, and parameters in the [Prompt Library](../prompt_engineering/overview.md). Every change is versioned automatically (`v1`, `v2`, `v3`, …), so you can compare configurations side-by-side and roll back if needed.

![](../_assets/images/47d07ba9338b-c8de88ac5fdc9c61f9251dbcd4ec4d5c4b7c88d3f2cb82ec7610bc8c7b396747.webp)

Your agent pulls the requested prompt version at runtime, so you can update prompts without redeploying code.

## Test in the Agent Playground

Connect your local agent to Opik with a single command:

```bash wordWrap
opik endpoint --project <project-name> -- python3 my_agent.py
```

Then run your agent from the Opik UI. Enter inputs, hit **Run**, and see the full result with traces — every LLM call, tool invocation, and sub-step captured in real time.

![Agent Playground with the Test input, Prompts, and Result panels](../_assets/images/3ee1a63da437-1f2899c8ecbf0af6bb78832312fb8773fddd2138fb4691f6532b5d9638ed3eb6.webp)

Use the **Prompts** panel, next to **Test input**, to edit the prompts your agent loads from the Prompt Library without changing code. The playground runs your agent with the unsaved edits so you can test before you save a new version.

## Roll out new versions

When you're happy with a prompt edit, save it as a new version in the Prompt Library and
update your code to pin to it (or keep it on `"latest"`). Every change is versioned, so you can
always roll back.

## More tools

#### [Prompt Playground](../prompt_engineering/playground.md)

Test and compare prompt variants side-by-side across models. Run against datasets for systematic evaluation.

#### [Optimization Runs](optimization-runs/overview.md)

Automatically optimize prompts and agent configurations using built-in optimization algorithms.