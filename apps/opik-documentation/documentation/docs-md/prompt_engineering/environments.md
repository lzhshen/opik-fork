> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# Environments

An environment, such as `production` or `staging`, points to one version of a prompt. Your code fetches the prompt by environment, and you choose which version each environment serves from the Opik UI or the SDK. To roll out a new version or roll back to an old one, deploy it to the environment. You don't need to change or redeploy your code.

## How environments work

* **Environments belong to the workspace.** You create them once and use them for every prompt in every project. Traces, spans, and threads use the same list of environments.
* **An environment points to one version per prompt.** When you deploy a version to `production`, the version that held `production` before loses it.
* **A version can hold several environments.** For example, `v4` can serve both `staging` and `development`.
* **New versions don't inherit environments.** When you save `v5`, `production` still points to the version you deployed last. Deploy `v5` when it's ready.

## Managing environments

To see and edit the environments of your workspace, select **Configuration** in the workspace sidebar and open the **Environments** tab.

![The Environments tab of the workspace Configuration page](../_assets/images/5d51c5e58c84-aacc45e847789411f1fcf7c7c64b93804a38a2a0d0ed75f8c60e60343656d604.webp)

To create an environment:

1. Click **Create environment**.
2. Enter a **Name** with letters, numbers, dashes, or underscores. The name must be unique in the workspace.
3. Optionally, add a **Description** and pick a color.
4. Click **Create environment**.

Use the row menu to **Edit**, **Clone**, or **Delete** an environment. The `production`, `staging`, and `development` environments always use their default colors.

You can also manage environments from code:

**`Python`**

```python title="Python" wordWrap
import opik

client = opik.Opik()

client.create_environment(name="staging", description="Pre-release checks")
environments = client.get_environments()
client.delete_environment("staging")
```

**`TypeScript`**

```ts title="TypeScript" wordWrap
import { Opik } from "opik";

const client = new Opik();

await client.createEnvironment("staging", { description: "Pre-release checks" });
const environments = await client.getEnvironments();
await client.deleteEnvironment("staging");
```

## Deploying a version

#### Opik UI

1. Open the prompt in the **Prompt library**.
2. Select the version in **Version history**.
3. Click **Deploy to** and select an environment.

The menu shows a check mark next to the environments the version already holds. For the other environments, it shows the version they point to now, for example **Currently v3**. Select an environment with a check mark to remove the version from it, or click **Remove from all** to remove the version from all of its environments.

![The Deploy to menu on a prompt version, with production currently on v3](../_assets/images/5b1b0fc54bde-e041b5d71592ad085b827bc016b66e2ef2eebd5059159cf84191a6b95788e610.webp)

Environment badges show next to each version in **Version history**, so you can see at a glance which version each environment serves.

#### Python SDK

Call `set_prompt_environments` with the full list of environments the version should hold:

```python wordWrap
import opik

client = opik.Opik()

# Deploy v4 to staging
client.set_prompt_environments(
    "travel-assistant-system",
    ["staging"],
    version="v4",
    project_name="travel-assistant",
)
```

The list replaces the environments of the version: an environment you leave out is removed from it. Pass `[]` to remove all of them. If you omit `version`, the SDK updates the latest version. Every environment must already exist in the workspace.

#### TypeScript SDK

Call `setPromptEnvironments` with the full list of environments the version should hold:

```ts wordWrap
import { Opik } from "opik";

const client = new Opik();

// Deploy v4 to staging
await client.setPromptEnvironments({
  promptName: "travel-assistant-system",
  environments: ["staging"],
  version: "v4",
  projectName: "travel-assistant",
});
```

The list replaces the environments of the version: an environment you leave out is removed from it. Pass `[]` to remove all of them. If you omit `version`, the SDK updates the latest version. Every environment must already exist in the workspace.

## Fetching a prompt by environment

Pass `environment` to get the version that the environment points to:

**`Python`**

```python title="Python" wordWrap
import opik

client = opik.Opik()

prompt = client.get_prompt(
    name="travel-assistant-system",
    environment="production",
    project_name="travel-assistant",
)
```

**`TypeScript`**

```ts title="TypeScript" wordWrap
import { Opik } from "opik";

const client = new Opik();

const prompt = await client.getPrompt({
  name: "travel-assistant-system",
  environment: "production",
  projectName: "travel-assistant",
});
```

`get_chat_prompt` and `getChatPrompt` accept `environment` too. You can't combine `environment` with `version`. If no version of the prompt holds the environment, the SDK returns `None` in Python and `null` in TypeScript.

> **Note**
>
> The SDKs cache fetched prompts for 300 seconds, so a running agent can take up to five minutes to pick up a new
> deployment. Set `OPIK_PROMPT_CACHE_TTL_SECONDS` to change the cache duration, or pass `no_cache=True` to
> `get_prompt` in Python to skip the cache.

## Promoting a version

A typical rollout with environments:

1. Save the new version, for example `v4`, from the UI or the SDK.
2. Deploy `v4` to `staging` and test it there. You can also run an [experiment](../evaluation/overview.md) on it to compare it with the version in production.
3. Deploy `v4` to `production`. Agents that fetch `production` load `v4` on their next fetch.
4. To roll back, deploy the previous version to `production` again.

## Separating development, staging, and production

Keep one project per agent and use one environment per stage, instead of a separate project or
workspace for each stage. Production and development traces then sit side by side, the agent's
prompts live in one Prompt Library, and you can compare stages with a filter.

#### Set the stage once per deployment

Set `OPIK_ENVIRONMENT` where the agent runs: for example
`development` on your machine, `staging` in the staging container, and `production` in the
production container. Set `OPIK_PROJECT_NAME` to the agent's project too (`travel-assistant` in
the example below), so its traces land next to its prompts. Every trace and span the SDK logs
gets that environment, unless your code passes its own `environment`. See
[Logging to a specific environment](../tracing/advanced/log_traces.md#logging-to-a-specific-environment).

#### Fetch the prompt for the same stage

`OPIK_ENVIRONMENT` only tags traces; it doesn't choose
which prompt version `get_prompt` returns. Pass the same value as `environment`:

**`Python`**

```python title="Python" wordWrap
import os
import opik

client = opik.Opik()

prompt = client.get_prompt(
    name="travel-assistant-system",
    environment=os.environ.get("OPIK_ENVIRONMENT", "development"),
    project_name="travel-assistant",
)
```

**`TypeScript`**

```ts title="TypeScript" wordWrap
import { Opik } from "opik";

const client = new Opik();

const prompt = await client.getPrompt({
  name: "travel-assistant-system",
  environment: process.env.OPIK_ENVIRONMENT ?? "development",
  projectName: "travel-assistant",
});
```

#### Filter by stage

Use the environment selector on the **Logs** page to look at one stage at a
time, including traces logged without an environment. From the SDK, filter searches with
`filter_string='environment = "production"'`.

#### Promote through the stages

Deploy a new prompt version to `staging`, check its traces and
experiments, then deploy it to `production`, as in [Promoting a version](#promoting-a-version).

> **Note**
>
> Environments don't have their own permissions: anyone who can edit prompts in the workspace can
> deploy a version to any environment, and anyone who can see the project sees every stage's traces.
> If production data must be visible to fewer people than development data, or must stay in a
> different region, use a separate workspace for production.

## Next steps

* [Version control](version-control.md): create and compare versions.
* [Getting started](getting-started.md): fetch prompts from your agent code.
* [Log traces](../tracing/advanced/log_traces.md): log traces with an environment, using the same list of environments.