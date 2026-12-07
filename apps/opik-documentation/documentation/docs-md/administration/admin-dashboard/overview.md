> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# Admin Dashboard

The Admin Dashboard is the central hub for managing your organization in Opik. From here, organization administrators can manage users, workspaces, authentication settings, and more.

> **Note**
>
> **Access requirement**: You must have the **Admin** organization role to access the Admin Dashboard. If you don't see the Admin option in your menu, contact your organization administrator.

## Accessing the Admin Dashboard

To open the Admin Dashboard:

1. Click on the **workspace selector** in the top navigation bar
2. Click the **settings icon** next to your organization name

![Accessing the Admin Dashboard](../../_assets/images/e0fb24b12321-7762a5e77fab5616e9ebb729b566cd77ec33b37935ba42da75d6ca56aa0c4341.webp)

## Dashboard sections

The Admin Dashboard provides access to the following sections:

### Workspaces

Manage the workspaces within your organization:

* **View all workspaces**: See a list of all workspaces in your organization.
* **Create workspaces**: Add new workspaces for different teams or projects.
* **Delete workspaces**: Remove workspaces that are no longer needed.

Learn more in [Workspaces](workspaces.md).

### Users

Manage user access to your organization:

* **View members**: See all users in your organization and their roles.
* **View pending invitations**: See pending invitations to your organization.
* **Remove users**: Revoke access for users who should no longer be in the organization.
* **Change roles**: Update user roles at the organization level.

Learn more in [Users](users.md).

### Roles & Permissions

Configure workspace-level access control:

* **View workspace roles**: See the available roles and their permissions.
* **Create custom roles**: Define custom roles tailored to your organization's needs.
* **Manage permissions**: Understand and configure the permission hierarchy.

Learn more in [Roles and Permissions](../roles_and_permissions.md).

### Authentication

Set up single sign-on authentication for your organization:

* **SAML configuration**: Configure SAML-based SSO with your identity provider.
* **OIDC configuration**: Set up OpenID Connect authentication.
* **JWT authentication**: Configure JWT token-based authentication.

Learn more in [Authentication Overview](../authentication/overview.md).

### Service Accounts

Manage programmatic access to Opik:

* **Create service accounts**: Set up accounts for automated systems and CI/CD pipelines.
* **Manage API keys**: Generate, regenerate, and revoke API keys.
* **Configure workspace access**: Define which workspaces each service account can access.

Learn more in [Service Accounts](service_accounts.md).

### Opik Usage

Track how many spans your organization logs:

* **Usage chart**: See spans per day or per month for any date range.
* **Filters**: Narrow the chart down to specific workspaces and projects.
* **Top 10**: See the workspaces and projects with the highest span usage.
* **Export**: Download the usage as a CSV file, as totals or broken down by workspace and project.

Learn more in [Opik Usage](opik_usage.md).

### Billing

> **Note**
>
> Billing management is available on Opik Cloud and Enterprise plans. This feature is not available in open-source deployments. [Reach out](https://www.comet.com/site/about-us/contact-us/) for billing inquiries.

Manage your organization's subscription and billing:

* **View current plan**: See your organization's subscription tier and usage.
* **Upgrade plan**: Move to a higher tier for additional features or capacity.
* **Manage payment methods**: Update credit card or billing information.
* **View invoices**: Access historical invoices and payment records.

## Next steps

* [Manage workspaces](workspaces.md) in your organization.
* [Invite users](users.md) and assign roles.
* [Configure SSO](../authentication/overview.md) for your organization.