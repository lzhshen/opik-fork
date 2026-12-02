> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# Overview

You can use Opik through [Comet's Managed Cloud offering](https://comet.com) or you can self-host Opik on your own infrastructure. When choosing to self-host Opik, you get access to all Opik features including tracing, evaluation, etc but without user management features.

If you choose to self-host Opik, you can choose between two deployment options:

1. [Local installation](local_deployment.md): Perfect to get started but not production-ready.
2. [Kubernetes installation](kubernetes.md): Production ready Opik platform that runs on a Kubernetes cluster.

## Getting started

If you would like to try out Opik locally, we recommend using our Local installation
script. Assuming you have `git` and `docker` installed, you can get started with
just one line of code:

#### Linux / Mac

```bash wordWrap
# Clone the Opik repository
git clone https://github.com/comet-ml/opik.git

# Navigate to the opik folder

cd opik

# Start the Opik platform

./opik.sh

```

#### Windows

```powershell wordWrap
# Clone the Opik repository
git clone https://github.com/comet-ml/opik.git

# Navigate to the opik folder
cd opik

# Start the Opik platform
powershell -ExecutionPolicy ByPass -c ".\opik.ps1"
```

Opik will now be available at

[[http://localhost:5173](http://localhost:5173)](http://localhost:5173)

and all traces logged from your local machine will be logged to this local Opik instance. In order for traces and other data
to be logged to your Opik instance, you need to make sure that the Opik SDK is configured to point to the Opik server
you just started. You can do this by running the following command:

```bash wordWrap
# Configure the Python SDK to point to the local Opik platform
opik configure --use_local
```

or by setting the `OPIK_URL_OVERRIDE` environment variable, which both the Python and TypeScript SDKs read:

```bash wordWrap
export OPIK_URL_OVERRIDE=http://localhost:5173/api
```

To learn more about how to manage you local Opik deployment, you can refer to our [local deployment guide](local_deployment.md).

> **Tip**
>
> **Connecting an AI coding assistant.** Open-source Opik deployments use the local
> [Opik MCP server](../prompt_engineering/mcp-server.md), run through `uvx` and pointed at your own instance, with no
> browser sign-in. `opik mcp configure` sets it up for your assistant (Claude Code, Codex, Cursor
> and more).

## SDK version compatibility

For self-hosted deployments, we recommend keeping the Opik server and SDKs on the latest versions for best compatibility. The Python SDK (`opik`), TypeScript SDK (`opik`), and Opik Agent Optimizer SDK (`opik-optimizer`) are designed to work with the latest Opik server release. Older SDK versions may not support newer server features, and newer SDK versions may require a minimum server version. Check the [changelog](https://www.comet.com/docs/opik/changelog) for version-specific compatibility notes.

## Advanced deployment options

If you would like to deploy Opik on a Kubernetes cluster, we recommend following our Kubernetes deployment guide [here](kubernetes.md).

## Comet managed deployments

The Opik platform is being developed and maintained by the Comet team. If you are looking for a managed deployment solution, feel free to reach out to the Comet team at [sales@comet.com](mailto:sales@comet.com) or visit the [Comet website](https://comet.com) to learn more.