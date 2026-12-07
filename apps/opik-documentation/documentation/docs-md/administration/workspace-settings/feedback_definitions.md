> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# Feedback Definitions

> Configure custom feedback types for evaluating LLM outputs

Feedback definitions allow you to create custom labels to systematically collect and analyze structured feedback on your LLM outputs.

## Using Feedback Definitions

Once created, feedback definitions appear in two places:

1. **Trace and thread sidebars** — Add scores when reviewing individual items.
2. **Annotation queues** — Pick which definitions annotators see when you create a queue.

![Annotation Queue Feedback Selection](../../_assets/images/3c738379dcaa-3ef5c788ee095080642b262c16eb046a65ac4851bd1d398d8fa78896d68ae8bb.webp)

> **Tip**
>
> You can also log feedback scores programmatically using the SDK. See the [SDK documentation](../../reference/overview.md) for details.

## Creating a Feedback Definition

![New Feedback Definition Modal](../../_assets/images/42200123ace0-2c79a89044197e3cb533a8a665c0b156ae2ea3698e34d18a09969020ce6abf3b.webp)

1. Click **Create new feedback definition**
2. Enter a **Name** for your feedback definition
3. Select the **Type**: Categorical or Numerical
4. Define the **Values** (for Categorical) or **Range** (for Numerical)

## Common Feedback Types

| Feedback Type    | Type        | Values                      |
| ---------------- | ----------- | --------------------------- |
| Thumbs Up / Down | Categorical | thumbs up, thumbs down      |
| Usefulness       | Categorical | Useful, Neutral, Not useful |
| Hallucination    | Categorical | Yes, No                     |
| Correct          | Categorical | Good, Bad                   |