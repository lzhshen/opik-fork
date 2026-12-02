> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# Opik 查询语言（OQL）

OQL 为 Opik 中的数据过滤提供了强大的类 SQL 语法。它与 `searchPrompts()`、`searchTraces()`、`searchThreads()` 等 SDK 方法配合使用，可通过表达力强的过滤条件精确查找所需数据。

## 运算符

### 字符串运算符

```typescript wordWrap
// Exact match
'name = "greeting-prompt"';

// Not equal
'name != "old-prompt"';

// Contains substring (case-insensitive)
'name contains "greeting"';

// Does not contain substring
'name not_contains "deprecated"';

// Starts with prefix
'name starts_with "prod-"';

// Ends with suffix
'name ends_with "-v2"';
```

### 比较运算符

```typescript wordWrap
// Greater than (alphabetical for strings, numeric for numbers)
'name > "m"'; // Names starting with n-z
'duration > 300'; // Threads longer than 300 seconds

// Less than (alphabetical for strings, numeric for numbers)
'name < "m"'; // Names starting with a-l
'number_of_messages < 5'; // Threads with fewer than 5 messages

// Greater than or equal
'feedback_scores.quality >= 0.8';

// Less than or equal
'duration <= 600';
```

### 数值运算符

```typescript wordWrap
// Equality
'number_of_messages = 3';

// Not equal
'duration != 0';

// Check if field is empty
'feedback_scores.quality is_empty';

// Check if field is not empty
'feedback_scores.quality is_not_empty';
```

### 日期时间运算符

```typescript wordWrap
// Use ISO 8601 format for dates
'start_time >= "2024-01-01T00:00:00Z"';
'end_time < "2024-12-31T23:59:59Z"';
```

### 枚举运算符

用于取值固定的一组字段，例如 `environment`：

```typescript wordWrap
// Exact match
'environment = "production"';

// Not equal
'environment != "development"';

// Match any of a set of values
'environment in ("production", "staging")';

// Exclude a set of values
'environment not_in ("development", "local")';
```

### 列表运算符

```typescript wordWrap
// Check if list contains value
'tags contains "production"';

// Check if list does not contain value
'tags not_contains "experimental"';
```

## 组合条件

使用 `AND` 组合多个过滤条件。只有所有条件都为真时，结果才会匹配：

```typescript wordWrap
// Multiple conditions with AND
'tags contains "production" AND name contains "greeting" AND created_by = "user@example.com"';

// Complex multi-field filtering
'name starts_with "prod-" AND tags contains "stable" AND name not_contains "deprecated"';
```

> **注意**
>
> 目前仅支持 `AND` 逻辑。OQL 中不提供 `OR` 逻辑。

## 示例

### 搜索提示词

```typescript wordWrap
import { Opik } from "opik";

const client = new Opik();

// Filter by single tag
const prod = await client.searchPrompts('tags contains "production"');

// Combine name pattern and tag
const approved = await client.searchPrompts(
  'name starts_with "prod-" AND tags contains "qa-approved"'
);

// Multiple conditions
const results = await client.searchPrompts(
  'created_by = "user@example.com" AND tags contains "production" AND name not_contains "deprecated"'
);
```

### 搜索线程

```typescript wordWrap
import { Opik } from "opik";

const client = new Opik();

// Filter by status
const activeThreads = await client.searchThreads({
  projectName: "my-project",
  filterString: 'status = "active"'
});

// Filter by duration and message count
const longConversations = await client.searchThreads({
  projectName: "my-project",
  filterString: 'duration > 300 AND number_of_messages >= 5'
});

// Filter by feedback score
const highQualityThreads = await client.searchThreads({
  projectName: "my-project",
  filterString: 'feedback_scores.quality > 0.8'
});

// Filter by empty feedback score
const unratedThreads = await client.searchThreads({
  projectName: "my-project",
  filterString: 'feedback_scores.quality is_empty'
});

// Filter by environment
const prodThreads = await client.searchThreads({
  projectName: "my-project",
  filterString: 'environment = "production"'
});

// Filter by multiple environments
const stagingOrProdThreads = await client.searchThreads({
  projectName: "my-project",
  filterString: 'environment in ("production", "staging")'
});

// Filter by tags and metadata
const importantProdThreads = await client.searchThreads({
  projectName: "my-project",
  filterString: 'tags contains "important" AND metadata.environment = "production"'
});

// Filter by date range
const recentThreads = await client.searchThreads({
  projectName: "my-project",
  filterString: 'start_time >= "2024-01-01T00:00:00Z"'
});

// Filter to threads that have comments
const commentedThreads = await client.searchThreads({
  projectName: "my-project",
  filterString: 'comments is_not_empty'
});
```

### 搜索 Trace

```typescript wordWrap
import { Opik } from "opik";

const client = new Opik();

// Filter by metadata
const traces = await client.searchTraces({
  projectName: "my-project",
  filterString: 'metadata.model = "gpt-5"'
});

// Filter by feedback scores
const goodTraces = await client.searchTraces({
  projectName: "my-project",
  filterString: 'feedback_scores.accuracy > 0.9'
});

// Filter by environment
const prodTraces = await client.searchTraces({
  projectName: "my-project",
  filterString: 'environment = "production"'
});

// Combine environment with other filters
const goodProdTraces = await client.searchTraces({
  projectName: "my-project",
  filterString: 'environment = "production" AND feedback_scores.accuracy > 0.9'
});

// Filter to traces nobody has commented on yet
const uncommentedTraces = await client.searchTraces({
  projectName: "my-project",
  filterString: 'comments is_empty'
});
```

> **注意**
>
> 相同的 OQL 语法适用于所有搜索方法（`searchPrompts()`、`searchTraces()`、`searchThreads()`）。
> 特定资源类型可能支持额外字段——请参阅各自的文档了解可用列。

## 语法规则

### 字符串值

字符串值始终用双引号包裹：

```typescript wordWrap
// ✅ Correct - double quotes around values
await client.searchPrompts('name = "my-prompt"');
await client.searchPrompts('tags contains "production"');

// ❌ Incorrect - missing quotes
await client.searchPrompts("name = my-prompt"); // Will fail

// ❌ Incorrect - single quotes
await client.searchPrompts("name = 'my-prompt'"); // Will fail
```

### 错误处理

```typescript wordWrap
try {
  const results = await client.searchPrompts("invalid syntax ===");
} catch (error) {
  console.error("Invalid OQL syntax:", error.message);
}
```

## 最佳实践

1. **使用描述性的标签层级** - 按 `"production"`、`"staging"`、`"team-alpha"` 这样的结构组织标签，便于高效过滤
2. **使用命名规范** - 采用一致的命名模式（例如 `"prod-"` 前缀）以实现强大的过滤能力
3. **处理错误** - 始终将 OQL 查询包裹在 try-catch 块中，以便优雅地处理语法错误