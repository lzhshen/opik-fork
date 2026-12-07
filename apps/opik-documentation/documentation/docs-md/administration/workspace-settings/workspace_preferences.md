> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# Workspace Preferences

Workspace preferences let workspace owners configure behavior settings that apply across the entire workspace.

> **Note**
>
> Only workspace owners can modify these preferences. See [Roles and Permissions](../roles_and_permissions.md) for details.

## Thread Timeout

Set how long a thread stays active before switching to inactive. Options range from 5 minutes up to 1 hour.

Once inactive, thread-level online scoring rules will automatically evaluate the conversation. Sending a new message reactivates the thread and restarts the cooldown timer. Existing feedback scores are preserved.

**Default:** 5 minutes

## Data Truncation in Tables

Control whether long text values are truncated in table views. When enabled, long values show an ellipsis (...) and you can click to view the full content.

**Default:** Enabled

> **Warning**
>
> Disabling truncation displays full content in tables but limits pagination to 10 items per page. Large amounts of data may cause slower page loading and increased memory usage.