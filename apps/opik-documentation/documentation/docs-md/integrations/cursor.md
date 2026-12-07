> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# Observability for Cursor with Opik

> Start here to integrate Opik into your Cursor-based genai application for end-to-end LLM observability, unit testing, and optimization.

> **Note**
>
> If you are looking at integrating Opik with your agent using cursor, check-out our pre-built prompt:
>
> <path class="st0" d="M457.43,125.94L244.42,2.96c-6.84-3.95-15.28-3.95-22.12,0L9.3,125.94c-5.75,3.32-9.3,9.46-9.3,16.11v247.99c0,6.65,3.55,12.79,9.3,16.11l213.01,122.98c6.84,3.95,15.28,3.95,22.12,0l213.01-122.98c5.75-3.32,9.3-9.46,9.3-16.11v-247.99c0-6.65-3.55-12.79-9.3-16.11h-.01ZM444.05,151.99l-205.63,356.16c-1.39,2.4-5.06,1.42-5.06-1.36v-233.21c0-4.66-2.49-8.97-6.53-11.31L24.87,145.67c-2.4-1.39-1.42-5.06,1.36-5.06h411.26c5.84,0,9.49,6.33,6.57,11.39h-.01Z" />
>
> Open in Cursor
>
> The guide below is for tracking your Cursor conversations in Opik rather than integrating your agent with Opik.

The Cursor extension for Opik allows you to log all your Cursor conversations to Opik. Once they are available in Opik,
you can easily review them and share them with your team.

> **Note**
>
> Cursor does not expose an OpenTelemetry exporter for its chat, so the extension is the supported
> way to get Cursor sessions into Opik. If you want the other direction, letting Cursor read your
> traces, score outputs and run evaluations from chat, the extension registers the
> [Opik MCP server](../prompt_engineering/mcp-server.md) for you; see the MCP Server Integration section on this page.

> **Looking to reduce Cursor spend rather than review sessions?**
>
> Opik shows you **what Cursor did**. If the question is **where the tokens went and how to spend
> fewer of them**, that is [Cost Intelligence](../cost_intelligence/overview.md): every Cursor API call
> captured on the wire and attributed to system prompt, tools, MCP servers and user input, per
> user and per repository, with policy controls that typically cut spend by 15% to 30%. Only
> counts and metadata leave the machine, never content. It runs side by side with this extension.

![](../_assets/images/961af3e9045d-dea2bdd12236d1dafae16f8d5c160b47ff0af0677bf5bc43f85653abeef706ec.webp)

## Installation

You can also install the Cursor extension manually by navigating to the `Extensions` tab at the top of the file sidebar and search for `Opik`.
From there, simply click on the `Install` button.

Install Cursor extension

### Configuring the extension

In order to use the extension, you will need to configure your Opik API key. There are a few ways to do this:

#### Extension settings

The most straightforward way to configure the extension is to use the extension settings.

When you install the extension, you will see the following modal in the bottom left of your screen:

![](../_assets/images/f44656ccf37f-df930205180780966049543aea016217e0f5b8a66e678ef9bf59aa06ce6fbf1b.webp)

In this modal, click on `Open Settings` and paste your Opik API key in the `Opik: Opik API Key` field.
You can find your API key in the [Opik dashboard](https://www.comet.com/api/my/settings).

#### Configuration file

You can also use a configuration file in your home directory (`~/.opik.config`). While you can create the file manually (reference documentation can be
found [here](../tracing/advanced/sdk_configuration.md)), assuming you have the Opik Python SDK installed we recommend using the `opik configure` command to create
the file for you.

Once the extension is installed, all your new Cursor conversations will be logged to Opik.

## MCP server

To let Cursor's agent read your traces, score outputs and run evaluations, connect
the [Opik MCP server](../prompt_engineering/mcp-server.md). One command sets it up and installs the Opik
skills:

```bash wordWrap
uvx opik mcp configure
```

## Token usage and cost

Each logged conversation turn also records how many tokens it used and what it cost. You will
see the model, the prompt and completion tokens, the cache read and write tokens, and an
estimated cost on the LLM span of every trace.

These numbers come from Cursor itself, using the Cursor account you are already signed in to.
You do not need a separate API key, and you do not need to be a team admin.

The token counts arrive a few seconds after the conversation is logged, so a trace may briefly
appear without them. A turn that did not result in a billable request, such as one you
cancelled, keeps its trace but has no usage attached.

To turn this off, set `Opik: Usage Enrichment Enabled` to false in the extension settings. Your
conversations are still logged, just without token counts or cost.

## Viewing your conversations

Once the extension is installed and configured, all your conversations will be available in the `cursor` project in Opik. To
view the full conversation, you can navigate to the `threads` tab and click on any of the chats.

You can also review individual LLM responses by clicking on a trace in the `traces` tab. In the traces sidebar view, you can
see the full cursor event data in the metadata section.