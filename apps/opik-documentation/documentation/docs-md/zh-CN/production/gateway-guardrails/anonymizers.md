> For clean Markdown of any page, append .md to the page URL.
> For a complete documentation index, see https://www.comet.com/docs/opik/llms.txt.

# 匿名化器

> **提示**
>
> 匿名化器在 Opik 的 **cloud** 和 **self-hosted** 安装中均可使用。

匿名化器会在敏感信息被记录到 Opik 之前，自动检测并替换个人可识别信息（PII）及其他敏感数据，帮助你保护 LLM 应用中的敏感信息。这确保满足隐私法规的合规要求，并避免敏感信息在 trace 数据中意外暴露。如果希望保留原始数据、仅按用户角色对部分用户做遮蔽，请参阅 [数据匿名化](../../administration/data_anonymization.md)。

![](../../../_assets/images/f4f2b4966ee9-27a58c6ff118ab08406f042da5ad5d2cc48742c3d80a73e8d85623acfe9c1709.webp)

# 工作原理

匿名化器会处理流经 Opik 追踪系统的所有数据（包括输入、输出和元数据），然后才将其存储或展示。它们应用一组规则来检测敏感信息，并用匿名化占位符替换。

匿名化会以自动且透明的方式发生：

1. **数据摄取**：当你把 trace 和 span 记录到 Opik 时
2. **规则应用**：已注册的匿名化器使用其配置的规则扫描数据
3. **替换**：敏感信息被替换为匿名化占位符
4. **存储**：Opik 中只存储匿名化后的数据

# 匿名化器的类型

## 基于规则的匿名化器

最常见的匿名化器类型使用模式匹配规则来识别并替换敏感信息。规则可以用多种格式定义：

### 正则规则

使用正则表达式匹配特定模式：

```python wordWrap
import opik
from opik.anonymizer import create_anonymizer

# Dictionary format
email_rule = {"regex": r"\b[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Z|a-z]{2,}\b", "replace": "[EMAIL]"}

# Tuple format
phone_rule = (r"\b\d{3}-\d{3}-\d{4}\b", "[PHONE]")

# Create anonymizer with multiple rules
anonymizer = create_anonymizer([email_rule, phone_rule])

# Register globally
opik.hooks.add_anonymizer(anonymizer)
```

### 函数规则

使用自定义 Python 函数实现更复杂的匿名化逻辑：

```python wordWrap
import opik
from opik.anonymizer import create_anonymizer

def mask_api_keys(text: str) -> str:
    """Custom function to anonymize API keys"""
    import re
    # Match common API key patterns
    api_key_pattern = r'\b(sk-[a-zA-Z0-9]{32,}|pk_[a-zA-Z0-9]{24,})\b'
    return re.sub(api_key_pattern, '[API_KEY]', text)

def anonymize_with_hash(text: str) -> str:
    """Replace emails with consistent hashes for tracking without exposing PII"""
    import re
    import hashlib
    
    def hash_replace(match):
        email = match.group(0)
        hash_val = hashlib.md5(email.encode()).hexdigest()[:8]
        return f"[EMAIL_{hash_val}]"
    
    email_pattern = r'\b[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Z|a-z]{2,}\b'
    return re.sub(email_pattern, hash_replace, text)

# Create anonymizer with function rules
anonymizer = create_anonymizer([mask_api_keys, anonymize_with_hash])
opik.hooks.add_anonymizer(anonymizer)
```

### 混合规则

组合不同的规则类型以实现全面的匿名化：

```python wordWrap
import opik
import opik.hooks
from opik.anonymizer import create_anonymizer

# Mix of dictionary, tuple, and function rules
mixed_rules = [
    {"regex": r"\b\d{3}-\d{2}-\d{4}\b", "replace": "[SSN]"},  # Social Security Numbers
    (r"\b\d{4}[- ]?\d{4}[- ]?\d{4}[- ]?\d{4}\b", "[CARD]"),  # Credit Cards
    lambda text: text.replace("CONFIDENTIAL", "[REDACTED]"),  # Custom replacements
]

anonymizer = create_anonymizer(mixed_rules)
opik.hooks.add_anonymizer(anonymizer)
```

## 自定义匿名化器

对于高级用例，可通过继承 `Anonymizer` 基类创建自定义匿名化器。

### 理解匿名化器的参数

实现自定义匿名化器时，你需要实现具有以下签名的 `anonymize()` 方法：

```python wordWrap
def anonymize(self, data, **kwargs):
    # Your anonymization logic here
    return anonymized_data
```

**`kwargs` 参数：**

`anonymize()` 方法还会通过 `**kwargs` 接收额外的上下文：

* **`field_name`**：表示正在匿名化的字段（`"input"`、`"output"`、`"metadata"`，或点号表示的嵌套字段名，如 `"metadata.email"`）
* **`object_type`**：正在处理的对象类型（`"span"`、`"trace"`）

**kwargs 何时可用？**

这些 kwargs 由 Opik 的内部数据处理器在将 trace 和 span 数据发送到后端之前匿名化时自动传入。这让你可以针对正在处理的字段应用不同的匿名化策略。

**示例：按字段匿名化**

```python wordWrap
from opik.anonymizer import Anonymizer
import opik.hooks

class FieldAwareAnonymizer(Anonymizer):
    def anonymize(self, data, **kwargs):
        field_name = kwargs.get("field_name", "")
        
        # Only anonymize the output field, leave input as-is for debugging
        if field_name == "output" and isinstance(data, str):
            import re
            # More aggressive anonymization for outputs
            data = re.sub(r'\b[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Z|a-z]{2,}\b', '[EMAIL]', data)
            data = re.sub(r'\b\d{3}-\d{3}-\d{4}\b', '[PHONE]', data)
        elif field_name == "metadata" and isinstance(data, dict):
            # Remove specific metadata fields entirely
            sensitive_keys = ["user_id", "session_token", "api_key"]
            for key in sensitive_keys:
                if key in data:
                    data[key] = "[REDACTED]"
        
        return data

# Register the field-aware anonymizer
opik.hooks.add_anonymizer(FieldAwareAnonymizer())
```

> **提示**
>
> `field_name` 和 `object_type` 这两个 kwargs 主要用于实现上下文感知的匿名化逻辑。如果你不需要按字段区分的行为，可以安全地忽略它们。

**示例：嵌套数据结构的匿名化**

此外，你可以继承 `RecursiveAnonymizer` 基类来处理嵌套数据结构。
这样可以对所有嵌套字段应用相同的匿名化逻辑。此时你需要实现
`anonymize_text()` 方法，而不是 `anonymize()`。

```python wordWrap
from typing import Any, Optional

from opik.anonymizer import RecursiveAnonymizer
import opik.hooks

class SSNAnonymizer(RecursiveAnonymizer):
    def anonymize_text(self, data: str, field_name: Optional[str] = None, **kwargs: Any) -> str:
        if field_name == "metadata.ssn":
            return "[SSN_REMOVED]"

        return data

```

### 高级自定义匿名化器示例

```python wordWrap
import opik
import opik.hooks
from opik.anonymizer import Anonymizer

class AdvancedPIIAnonymizer(Anonymizer):
    def anonymize(self, data, **kwargs):
        """Custom anonymizer with advanced PII detection and removal."""
        field_name = kwargs.get("field_name")
        object_type = kwargs.get("object_type")

        # Handle different data types
        if isinstance(data, dict):
            # Remove sensitive keys entirely
            if "api_key" in data:
                del data["api_key"]
            if "password" in data:
                del data["password"]

            # Anonymize specific fields
            for key, value in data.items():
                if key.lower() in ["email", "user_email"]:
                    data[key] = "[EMAIL_REDACTED]"
                elif key.lower() in ["phone", "telephone", "mobile"]:
                    data[key] = "[PHONE_REDACTED]"

        elif isinstance(data, str):
            # Apply string-based anonymization
            import re
            # Names (simple heuristic)
            data = re.sub(r'\b[A-Z][a-z]+ [A-Z][a-z]+\b', '[NAME]', data)
            # Addresses
            data = re.sub(r'\d+\s+\w+\s+(Street|St|Avenue|Ave|Road|Rd|Drive|Dr)\b', '[ADDRESS]', data)

        return data

# Register the custom anonymizer
opik.hooks.add_anonymizer(AdvancedPIIAnonymizer())
```

# 使用示例

## 基础设置

下面是一个完整示例，展示如何为一个简单的 LLM 应用设置匿名化：

```python wordWrap
import opik
import opik.hooks
from opik.anonymizer import create_anonymizer

# Define PII anonymization rules
pii_rules = [
    # Email addresses
    {"regex": r"\b[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Z|a-z]{2,}\b", "replace": "[EMAIL]"},
    # Phone numbers (US format)
    {"regex": r"\b\d{3}-\d{3}-\d{4}\b", "replace": "[PHONE]"},
    # Social Security Numbers
    {"regex": r"\b\d{3}-\d{2}-\d{4}\b", "replace": "[SSN]"},
    # Credit card numbers
    {"regex": r"\b\d{4}[- ]?\d{4}[- ]?\d{4}[- ]?\d{4}\b", "replace": "[CARD]"},
]

# Create and register anonymizer
anonymizer = create_anonymizer(pii_rules)
opik.hooks.add_anonymizer(anonymizer)

# Now all traced functions will automatically anonymize PII
@opik.track
def process_customer_data(customer_info):
    """This function processes customer data with automatic PII anonymization"""
    # The input and output will be automatically anonymized
    return f"Processed customer: {customer_info}"

# Example usage - PII will be automatically anonymized in traces
result = process_customer_data("John Doe, email: john@example.com, phone: 555-123-4567")
```

## 高级配置

面向更复杂的匿名化场景：

```python wordWrap
import opik
import opik.hooks
from opik.anonymizer import create_anonymizer, Anonymizer

class ComplianceAnonymizer(Anonymizer):
    """Enterprise-grade anonymizer for compliance requirements"""

    def __init__(self, compliance_level="standard"):
        self.compliance_level = compliance_level
        self.sensitive_fields = {
            "standard": ["email", "phone", "ssn"],
            "strict": ["email", "phone", "ssn", "name", "address", "dob"],
            "minimal": ["ssn", "password"]
        }

    def anonymize(self, data, **kwargs):
        field_name = kwargs.get("field_name", "")

        if isinstance(data, dict):
            # Process dictionary fields
            for key, value in list(data.items()):
                if key.lower() in self.sensitive_fields[self.compliance_level]:
                    data[key] = f"[{key.upper()}_REDACTED]"

        elif isinstance(data, str):
            # Apply string-level anonymization based on the compliance level
            if self.compliance_level == "strict":
                # More aggressive anonymization
                import re
                data = re.sub(r'\b[A-Z][a-z]+ [A-Z][a-z]+\b', '[NAME]', data)
                data = re.sub(r'\b\d{1,4}\s+\w+\s+\w+\b', '[ADDRESS]', data)

        return data

# Set up multi-layer anonymization
opik.hooks.clear_anonymizers()  # Clear any existing anonymizers

# Layer 1: Basic PII patterns
basic_rules = [
    (r"\b[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Z|a-z]{2,}\b", "[EMAIL]"),
    (r"\b\d{3}-\d{3}-\d{4}\b", "[PHONE]"),
]
opik.hooks.add_anonymizer(create_anonymizer(basic_rules))

# Layer 2: Compliance-specific anonymization
opik.hooks.add_anonymizer(ComplianceAnonymizer(compliance_level="standard"))

# Layer 3: Custom business logic
def remove_internal_identifiers(text):
    """Remove company-specific internal identifiers"""
    import re
    return re.sub(r'\bEMP-\d{6}\b', '[EMPLOYEE_ID]', text)

opik.hooks.add_anonymizer(create_anonymizer(remove_internal_identifiers))
```

## 使用第三方 PII 库

除了正则和自定义 Python 函数，你还可以复用已有的 PII 检测 / 脱敏工具，例如 Microsoft Presidio 或云 API（AWS Comprehend、Google Cloud DLP、Azure AI Language）。
这些工具可以封装在 Opik 匿名化器中，使 **所有 trace 数据在被记录前就已脱敏**。
通常有两种集成第三方工具的方式：

1. **本地开源库**，运行在你的应用或自托管 Opik 部署内部
   （例如 Microsoft Presidio、`scrubadub`）。
2. **托管云服务**，由你的匿名化器通过其 SDK 调用
   （例如 AWS Comprehend PII、Google Cloud DLP、Azure AI Language PII）。

> **提示**
>
> 第三方匿名化器本质上就是自定义匿名化器。
> 你在 `anonymize()` 或函数规则中调用外部引擎，
> 然后把脱敏后的数据返回给 Opik。

---

### 示例：Microsoft Presidio（开源，本地运行）

首先，在你的环境中安装 Presidio：

```bash wordWrap
pip install presidio-analyzer presidio-anonymizer
```

然后创建一个委托给 Presidio 的 Anonymizer：

```python wordWrap
from typing import Any

import opik.hooks
from opik.anonymizer import RecursiveAnonymizer

from presidio_analyzer import AnalyzerEngine
from presidio_anonymizer import AnonymizerEngine
from presidio_anonymizer.entities import OperatorConfig

class PresidioPIIAnonymizer(RecursiveAnonymizer):
    """Use Microsoft Presidio to detect and anonymize PII in text.
    This anonymizer is a simple wrapper around Presidio's built-in anonymizer engine.
    It extends the RecursiveAnonymizer base class to support nested data structures.
    """
    def __init__(self, language: str="en",  max_depth: int=10):
        super().__init__(max_depth=max_depth)
        self.language = language
        self.analyzer = AnalyzerEngine()
        self.anonymizer = AnonymizerEngine()

    def anonymize_text(self, data: str, **kwargs: Any) -> str:
        # 1) Detect PII entities in the text
        results = self.analyzer.analyze(
            text=data,
            language=self.language,
            entities=None,  # detect all supported entities
        )
        if not results:
            return data

        # 2) Apply Presidio anonymization
        operators = {
            "DEFAULT": OperatorConfig("replace", {"new_value": "[PII]"}),
            # You can customize per entity type if needed, for example:
            # "PHONE_NUMBER": OperatorConfig("mask", {"masking_char": "*", "chars_to_mask": 8}),
        }
        anon_result = self.anonymizer.anonymize(
            text=data,
            analyzer_results=results,
            operators=operators,
        )
        return anon_result.text

# Register the Presidio-based anonymizer globally
opik.hooks.add_anonymizer(PresidioPIIAnonymizer())
```

> **提示**
>
> 你可以通过注册多个匿名化器，把 Presidio 匿名化器与现有的正则/函数规则结合使用；它们会按顺序应用。

## 与框架集成

匿名化器可与所有 Opik 集成无缝协作：

### OpenAI 集成

```python wordWrap
import opik
import opik.hooks
from opik.anonymizer import create_anonymizer
from opik.integrations.openai import track_openai
import openai

# Set up anonymization
pii_rules = [
    {"regex": r"\b[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Z|a-z]{2,}\b", "replace": "[EMAIL]"},
    {"regex": r"\b\d{3}-\d{3}-\d{4}\b", "replace": "[PHONE]"},
]
opik.hooks.add_anonymizer(create_anonymizer(pii_rules))

# Enable OpenAI tracking with automatic anonymization
client = track_openai(openai.OpenAI())

# PII in prompts will be automatically anonymized in traces
response = client.chat.completions.create(
    model="gpt-3.5-turbo",
    messages=[{
        "role": "user",
        "content": "Help me draft an email to john.doe@company.com about his phone number 555-123-4567"
    }]
)
```

### LangChain 集成

```python wordWrap
import opik
import opik.hooks
from opik.anonymizer import create_anonymizer
from opik.integrations.langchain import OpikTracer
from langchain_openai import ChatOpenAI
from langchain.schema import HumanMessage

# Configure anonymization - mix regex and callable function
def mask_credit_cards(text: str) -> str:
    """Partial masking: show first 4 and last 4 digits, mask the middle"""
    import re
    def partial_mask(match):
        card = match.group(0).replace('-', '').replace(' ', '')
        if len(card) >= 8:
            return card[:4] + '*' * (len(card) - 8) + card[-4:]
        return '[CARD]'
    return re.sub(r'\b\d{4}[- ]?\d{4}[- ]?\d{4}[- ]?\d{4}\b', partial_mask, text)

anonymizer_rules = [
    # Email pattern (regex tuple)
    (r"\b[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Z|a-z]{2,}\b", "[EMAIL]"),
    # Callable function for smart masking
    mask_credit_cards,
]
opik.hooks.add_anonymizer(create_anonymizer(anonymizer_rules))

# Set up LangChain with Opik tracing
llm = ChatOpenAI(callbacks=[OpikTracer()])

# All inputs and outputs will be automatically anonymized
messages = [HumanMessage(content="Contact sarah@example.com about card 4532-1234-5678-9010")]
result = llm.invoke(messages)
```

# 配置选项

## 最大深度

控制嵌套数据结构的处理深度：

```python wordWrap
from opik.anonymizer import create_anonymizer

rules = [{"regex": r"\b\d{3}-\d{3}-\d{4}\b", "replace": "[PHONE]"}]

# Default max_depth is 10
anonymizer = create_anonymizer(rules, max_depth=5)
```

## 多个匿名化器

注册多个匿名化器，它们会按顺序应用：

```python wordWrap
import opik
import opik.hooks
from opik.anonymizer import create_anonymizer

# Clear existing anonymizers
opik.hooks.clear_anonymizers()

# Add multiple anonymizers in order
opik.hooks.add_anonymizer(create_anonymizer([
    {"regex": r"\b[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Z|a-z]{2,}\b", "replace": "[EMAIL]"}
]))

opik.hooks.add_anonymizer(create_anonymizer([
    {"regex": r"\b\d{3}-\d{3}-\d{4}\b", "replace": "[PHONE]"}
]))

# Check if any anonymizers are registered
if opik.hooks.has_anonymizers():
    print(f"Active anonymizers: {len(opik.hooks.get_anonymizers())}")
```

# 最佳实践

## 规则顺序

规则按定义顺序应用。更具体的模式应放在更宽泛的模式之前：

```python wordWrap
rules = [
    # Specific: Credit cards (more specific pattern first)
    {"regex": r"\b4\d{3}[- ]?\d{4}[- ]?\d{4}[- ]?\d{4}\b", "replace": "[VISA_CARD]"},
    # General: Any credit card
    {"regex": r"\b\d{4}[- ]?\d{4}[- ]?\d{4}[- ]?\d{4}\b", "replace": "[CARD]"},
    # General: Any number sequence
    {"regex": r"\b\d{4,}\b", "replace": "[NUMBER]"},
]
```

## 性能考虑

* 在实现自定义匿名化函数时，对大型数据集使用预编译的正则模式以提升性能。注意：Opik 的 `RegexRule` 会在创建规则时自动编译模式。
* 保持规则数量合理，避免影响性能
* 考虑使用更具体的模式以减少误报

```python wordWrap
import re
from opik.anonymizer import create_anonymizer

# Pre-compile regex for better performance
EMAIL_PATTERN = re.compile(r"\b[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Z|a-z]{2,}\b")

def efficient_email_anonymizer(text):
    return EMAIL_PATTERN.sub("[EMAIL]", text)

anonymizer = create_anonymizer(efficient_email_anonymizer)
```

## 测试匿名化器

务必测试你的匿名化规则，确保其工作正常：

```python wordWrap
from opik.anonymizer import create_anonymizer

# Define your rules
rules = [
    {"regex": r"\b[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Z|a-z]{2,}\b", "replace": "[EMAIL]"},
    {"regex": r"\b\d{3}-\d{3}-\d{4}\b", "replace": "[PHONE]"},
]

anonymizer = create_anonymizer(rules)

# Test with sample data
test_data = "Contact John at john.doe@company.com or call 555-123-4567"
anonymized = anonymizer.anonymize(test_data)
print(anonymized)  # Should output: "Contact John at [EMAIL] or call [PHONE]"

# Test with nested data
test_nested = {
    "user": {
        "email": "user@example.com",
        "phone": "555-987-6543",
        "notes": "Called regarding john@company.com"
    }
}
anonymized_nested = anonymizer.anonymize(test_nested)
print(anonymized_nested)
```

# 故障排查

## 常见问题

**匿名化器不生效：**

* 确认匿名化器已通过 `opik.hooks.add_anonymizer()` 注册
* 使用正则测试工具检查你的模式是否正确
* 如有需要，确认已调用 `opik.flush_tracker()`

**性能问题：**

* 降低正则模式的复杂度
* 限制已注册匿名化器的数量
* 考虑使用更具体的模式以减少处理开销

**误报：**

* 让你的正则模式更具体
* 用有代表性的数据充分测试
* 考虑使用负向后行/先行断言

# 安全考虑

* **充分测试**：始终用有代表性的数据测试匿名化规则
* **定期更新**：随着应用演进，审查并更新模式
* **合规**：确保你的匿名化方式满足监管要求
* **备份策略**：考虑匿名化失败时如何处理
* **访问控制**：限制对原始数据和匿名化规则的访问

> **警告**
>
> 请记住，匿名化是单向过程——一旦数据在 Opik 中被匿名化，原始值就无法恢复。请据此规划你的匿名化策略。