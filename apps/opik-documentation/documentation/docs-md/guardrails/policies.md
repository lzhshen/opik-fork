> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# Policies

A **policy** is a named group of one or more rules, stored in your Opik workspace. Your application references the policy by name rather than spelling out the checks itself.

That splits the work cleanly in two. Policies are created and edited **in the Opik UI**, and the SDK's job is to fetch them and run the checks. Changing what a guardrail enforces — adding a category of personal data, restricting another topic — is something a teammate does in the UI, with no code change and no redeploy.

This is how we recommend running guardrails. It keeps the checks visible to everyone on the team, lets you tighten them in response to something you saw in production without waiting on a release, and applies the same protection consistently across every application that references the policy.

![](../_assets/images/ec45783bd81a-21f9ed08c3b790a067ab566f8daf222b3990354e15b7ab9499e4bcc6fd2a3265.webp)

## Create a policy

Open **Guardrails** in the sidebar, then choose **Create policy**.

A policy has a name, an optional description, an execution scope, and the rules it runs.

#### Name it

The name is what your application passes to the SDK, so pick something that reads well in code — `no-contact-information`, `support-tone`. Names are unique within a workspace.

> **Warning**
>
> Applications reference a policy by name. Renaming a policy that is already in use breaks every application still asking for the old name, so treat the name as part of your public interface.

#### Choose an execution scope

* **On request** — the policy applies only to applications that name it. This is the default.
* **Global** — the policy applies to every application in the workspace, whether or not it names the policy. Use this for baseline protection you want enforced everywhere, such as blocking personal data.

#### Switch on the rules it runs

Turn on the checks you want and configure each one. A policy holds at most one rule of each type, so a policy is a set of distinct checks rather than a list that can repeat.

![](../_assets/images/80cd18206dce-be015366e7565053895392728bae4cfd9d10630cb85f7dad7be6f4c8afdc0da9.webp)

A policy can hold the **PII**, **Topic**, and **Prompt injection** rules. PII asks which categories of personal data to block, Topic takes lists of allowed and restricted topics, and prompt injection has nothing to configure.

The rule types are described in full on the [Rules](guardrails.md) page. The **LLM judge** and **custom classifier** rules are not stored in policies: [define them in code](guardrails.md#defining-rules-in-code).

> **Tip**
>
> Rather than putting every check into one large policy, split them by what they protect against. A guardrail can be built from several policies at once, and small policies are far easier to reuse across applications.

## Use a policy in your application

Build a guardrail from stored policies with `Guardrail.from_stored_policies`, then call `validate` exactly as you would with a guardrail defined in code:

```python wordWrap
from opik.guardrails import Guardrail
from opik import exceptions

guardrail = Guardrail.from_stored_policies(names=["no-contact-information"])

try:
    guardrail.validate("Call me at 555-0123")
except exceptions.GuardrailValidationFailed as e:
    print("Guardrail failed:", e)
```

Pass several names to combine policies. Their rules are checked together as one set, and the guardrail fails if any single rule fails:

```python wordWrap
guardrail = Guardrail.from_stored_policies(
    names=["no-contact-information", "support-tone"],
)
```

**Global** policies are included automatically, so a workspace-wide rule applies even to an application that names nothing:

```python wordWrap
# Runs every global policy in the workspace
guardrail = Guardrail.from_stored_policies()
```

A few things worth knowing about the call:

* Policies are read **once**, when you build the guardrail. Build it at startup rather than on every request, and restart (or rebuild the guardrail) to pick up a change made in the UI.
* Every name you pass must exist. A name that does not is an error, rather than a check quietly not running.

## Manage policies

The **Guardrails** page lists every policy in the workspace with the rules it holds, its execution scope, and who created it and when it last changed. Selecting a row opens the policy for editing, and the row menu offers **Duplicate** — a quick way to build a variant without retyping the rules.

Saved changes apply to every application that references the policy the next time it builds its guardrail.

## Next steps

#### [Rules](guardrails.md)

What each of the five rule types checks, and how to configure it.

#### [Custom models](custom-guardrails.md)

Fine-tune a model for a check the built-in rules do not cover.