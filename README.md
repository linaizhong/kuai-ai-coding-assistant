# Kuai AI Assistant - IntelliJ IDEA Plugin

[![IntelliJ Plugin](https://img.shields.io/badge/IntelliJ-Plugin-blue.svg)](https://www.jetbrains.com/idea/)
[![Java](https://img.shields.io/badge/Java-17+-orange.svg)](https://www.oracle.com/java/)
[![License](https://img.shields.io/badge/license-Apache%202.0-red.svg?style=flat-square)](LICENSE)

An intelligent IntelliJ IDEA plugin that leverages multiple AI models to help you create, develop, debug, and manage Java projects with natural language commands.

## 🌟 Features

### 🤖 Multi-Provider AI Support
- **Anthropic Claude** (Claude 3.5 Sonnet, Claude 3 Opus)
- **OpenAI** (GPT-4, GPT-4 Turbo, GPT-3.5)
- **Google Gemini** (Gemini Pro, Gemini Ultra)
- **xAI Grok** (Grok models)
- **DeepSeek** (DeepSeek Coder)
- **Mistral AI** (Mistral models)
- **Cohere** (Command models)
- **Ollama** (Local models - Qwen, CodeLlama, Llama, etc.)

### 🏗️ AI-Powered Project Generation
- **17 Project Templates** across multiple categories:
  - Desktop Applications (Console, Swing, JavaFX, SWT)
  - Web Backend (Spring Boot, Quarkus, Micronaut)
  - Full Stack (Spring + React/Vue, GraphQL)
  - Microservices (Spring Cloud)
  - Data & Batch Processing
  - Libraries & Mobile Apps

- **Intelligent Code Generation**:
  - Automatically extracts and saves code files from AI responses
  - Supports 30+ file types (Java, XML, JSON, YAML, Kotlin, JavaScript, etc.)
  - Creates proper directory structures
  - Generates complete Maven/Gradle configurations

- **Smart Project Opening**:
  - Automatically detects complete projects
  - Offers to open newly created projects
  - Refreshes IDE to show new files

### 📋 Interactive Project Planning (NEW!)
- **AI-Guided Planning** - Interactive Q&A approach to project planning
- **6 Planning Phases**:
  1. Project Basics (name, purpose, audience)
  2. Requirements (features, performance, security)
  3. Architecture (monolith vs microservices, database)
  4. Tech Stack (frameworks, languages, integrations)
  5. Timeline (duration, team size, milestones)
  6. Risks (concerns, challenges, mitigation)

- **Comprehensive Plan Generation**:
  - Project overview & objectives
  - Architecture design & components
  - Technology stack justification
  - Database schema design
  - API design (REST/GraphQL)
  - Implementation roadmap (4 phases)
  - Task breakdown with estimates
  - Risk assessment & mitigation
  - Success criteria

- **Plan Management**:
  - Save plans to `.ai-plans/` folder
  - Export to Markdown format
  - Generate actual projects from plans
  - Auto-sync with Project Creation

### 🐛 Debug Automation (NEW!)
- **Automatic Error Detection** - Monitors compilation, runtime, and test errors
- **4 Error Types Supported**:
  1. Compilation errors (syntax, type mismatches)
  2. Runtime exceptions (NPE, ArrayIndexOutOfBounds)
  3. Test failures (JUnit, assertion errors)
  4. Manual submissions (describe any issue)

- **AI-Powered Fix Suggestions**:
  - Root cause analysis
  - Complete fixed code (ready to apply)
  - Confidence rating (⭐ to ⭐⭐⭐⭐⭐)
  - Prevention tips
  - Alternative approaches if first fix fails

- **One-Click Fix Application**:
  - Review fix in diff view
  - Apply with single click
  - Automatic recompilation
  - Verification (✅ or retry)
  - Max 3 attempts with alternatives

- **Debug Skills** (5 specialized skills):
  - Fix Compilation Error
  - Debug Runtime Exception
  - Fix Test Failure
  - Debug Performance Issues
  - Universal Debugger

### 💬 Interactive AI Chat
- **Streaming Responses** - See AI responses in real-time
- **Conversation History** - Save and replay conversations
- **Context-Aware** - Include project context in requests
- **Template System** - 18 built-in prompt templates
- **Export to Markdown** - Save conversations for documentation
- **Debug Integration** - 🐛 Debug button for instant error analysis

### 🎯 AI Skills System
- **Browse & Execute** - Skills tab with categorized AI capabilities
- **Context-Aware** - Skills adapt to current editor context
- **Custom Parameters** - Configure each skill with options
- **Recent Skills** - Quick access to frequently used skills
- **External Tools** - Integration with Git, Maven, Docker, etc.

### 📝 Built-in Template Library
18+ professional templates across 10 categories:

| Category | Templates |
|----------|-----------|
| **Code Generation** | Create Class, Create Interface, Create REST API |
| **Code Review** | Review Code, Security Review |
| **Documentation** | Generate JavaDoc, API Documentation, README |
| **Testing** | Generate Tests, Test Cases |
| **Refactoring** | Refactor Code, Optimize Performance |
| **Bug Fixing** | Debug Issue, Fix Bug |
| **Debugging** | Fix Compilation Error, Debug Runtime Exception, Fix Test Failure |
| **Architecture** | Design Pattern, System Design |
| **Database** | SQL Query, Database Schema |
| **General** | Explain Code, Best Practices |

### ⚙️ Complete Configuration
- **Flexible Settings Dialog** with 3 tabs:
  - **AI Model**: Provider, model selection, API keys, generation parameters
  - **Project Config**: All project metadata, build tools, Java versions
  - **Advanced**: Technology stack, features, dependencies

- **Generation Parameters**:
  - Temperature control (0.0 - 2.0)
  - Max tokens (100 - 32,000)
  - Streaming mode toggle

- **Debug Automation Settings**:
  - Enable/disable automatic detection
  - Error types to monitor
  - Notification behavior
  - Auto-apply fixes (with confirmation)
  - Max fix attempts
  - Verification options

### 🎨 User Interface
- **Tool Window** with 5 tabs:
  - Welcome - Quick overview and getting started
  - AI Chat - Interactive conversation interface (with 🐛 Debug button)
  - Planning - Interactive project planning with Q&A
  - Skills - Browse and execute AI skills
  - Templates - Access and create prompt templates

- **Debug Dialog**:
  - Error summary with location
  - AI analysis (streaming)
  - Fixed code with diff view
  - Confidence indicator
  - One-click apply & verify

- **Optimized Layout**:
  - 400px max width for configuration panel
  - Responsive design
  - Vertical scrolling support
  - Clean, professional interface

## 📦 Installation

### From Marketplace (Coming Soon)
1. Open IntelliJ IDEA
2. Go to **Settings/Preferences** → **Plugins**
3. Click **Marketplace**
4. Search for "Kuai AI Assistant"
5. Click **Install**
6. Restart IDE

### From Source
```bash
# Clone the repository
git clone https://github.com/yourusername/kuai-project-ai-plugin.git

# Navigate to the project
cd kuai-project-ai-plugin

# Build the plugin
./gradlew buildPlugin

# The plugin will be in: build/distributions/
```

### Manual Installation
1. Download the plugin `.zip` from releases
2. Open IntelliJ IDEA
3. Go to **Settings/Preferences** → **Plugins**
4. Click ⚙️ → **Install Plugin from Disk**
5. Select the downloaded `.zip` file
6. Restart IDE

## 🚀 Quick Start

### 1. Configure AI Provider

**Option A: Using Cloud AI (Recommended)**
1. Click **⚙️ Settings** in AI Chat tab
2. Go to **AI Model** tab
3. Select provider (Anthropic Claude or OpenAI)
4. Enter your API key
5. Click **Test Connection** to verify
6. Click **Save & Close**

**Option B: Using Local AI (Ollama)**
1. Install [Ollama](https://ollama.ai)
2. Pull a model: `ollama pull qwen:7b`
3. In plugin settings, select **Ollama**
4. No API key needed!
5. Click **Test Connection**

### 2. Plan Your Project (NEW!)

**Interactive Planning Workflow:**
1. Click **Planning** tab in AI Assistant
2. Click **New Plan** button
3. Select project type (e.g., "REST API Backend")
4. Answer AI's questions across 6 phases:
   ```
   Phase 1: Project Basics
   - What is your project name?
   - What's the main purpose?
   - Who are the target users?

   Phase 2: Requirements
   - Key features? (3-5 main features)
   - Performance needs?
   - Security requirements?

   Phase 3: Architecture
   - Monolith or microservices?
   - Database type?
   - API style (REST, GraphQL)?

   Phase 4: Tech Stack
   - Programming language & framework?
   - Frontend technology?
   - Third-party integrations?

   Phase 5: Timeline
   - Target completion time?
   - Team size?
   - Hard deadlines?

   Phase 6: Risks
   - Main concerns?
   - Technical challenges?
   - Biggest risks?
   ```

5. AI generates comprehensive plan with:
  - Architecture diagram
  - Tech stack recommendations
  - Database schema
  - API endpoints
  - **60+ tasks with estimates**
  - Risk mitigation strategies

6. Review plan, click **Save**
7. Click **Generate Project** → Opens Project Creation with pre-filled config
8. Your project is created based on the plan! 🎉

### 3. Debug Your Code (NEW!)

**Method 1: Automatic Detection**
```
1. Write code with an error
2. Save file (triggers compilation)
3. ❌ Compilation fails
4. Notification appears: "Compilation Error Detected"
5. Click "Analyze with AI"
6. Debug Dialog opens with analysis
7. Review AI's fix
8. Click "Apply Fix"
9. ✅ Error resolved automatically!
```

**Method 2: Manual Debug**
```
1. Click 🐛 Debug button (in AI Chat or main toolbar)
2. Paste error message or describe issue
3. Click "Analyze"
4. Review fix suggestion
5. Click "Apply Fix"
6. Done!
```

**Method 3: Via Skills Tab**
```
1. Go to Skills tab
2. Select "Fix Compilation Error" skill
3. Configure parameters if needed
4. Click "Execute"
5. Debug Dialog opens automatically
```

**Debug Workflow:**
```
Error Detected → Notification → Analyze with AI →
Root Cause Explanation → Fixed Code (with ⭐⭐⭐⭐⭐) →
Apply Fix → Recompile → ✅ Verified or 🔄 Try Alternative
```

### 4. Create Your First Project

**Method 1: From Planning (Recommended)**
1. Complete project planning (see step 2 above)
2. Click **Generate Project** button in Planning tab
3. Configuration auto-filled from plan
4. Click **Generate Project**
5. Project created with perfect structure!

**Method 2: Direct Project Creation**
1. Click **Create Project** button in Welcome tab
2. Configure project in right panel:
  - Project Name: `my-spring-api`
  - Build Tool: `Maven`
  - Java Version: `17`
  - Framework: `Spring Boot`
3. Click **Generate Project**
4. Wait for AI to generate code
5. Click **Yes** when asked to open project
6. Your new project opens automatically! 🎉

**Method 3: Using AI Chat** (For adding code to existing projects)
1. Go to **AI Chat** tab
2. Type: "Create a Spring Boot REST controller for user management"
3. Press **Send** or Ctrl+Enter
4. Files are automatically saved to your project
5. Refresh project to see new files

### 5. Use Skills

1. Go to **Skills** tab
2. Browse categories or search
3. Select a skill:
  - **Debugging**: Fix errors, analyze performance
  - **Code Generation**: Create classes, APIs
  - **Code Review**: Get AI code reviews
4. Configure parameters if needed
5. Click **Execute**
6. Results appear in output or dialog

### 6. Use Templates

1. Go to **Templates** tab (or press Ctrl+Alt+T)
2. Browse categories or search
3. Select a template (e.g., "Create Java Class")
4. Fill in variables:
  - Class name: `UserService`
  - Package: `com.example.service`
5. Click **Use Template**
6. Review and send the generated prompt

### 7. Manage Conversations

1. Chat sessions auto-save (if "Save to history" is checked)
2. Go to **History** tab to browse
3. Click a conversation to load it
4. Export conversations to Markdown for documentation
5. Delete old conversations to clean up

## 💡 Usage Examples

### Example 1: Plan and Create a Microservices Project

```
1. Go to Planning tab
2. Click "New Plan"
3. Select "Microservices"
4. Answer questions:
   - Name: "E-commerce Platform"
   - Purpose: "Online shopping with microservices"
   - Features: "User auth, products, cart, orders, payments"
   - Architecture: "Microservices"
   - Database: "PostgreSQL + Redis"
   - Stack: "Java Spring Boot, React"
   - Team: "3 developers, 4 months"

5. AI generates plan with:
   - 5 microservices (User, Product, Cart, Order, Payment)
   - Spring Cloud architecture
   - API Gateway + Service Discovery
   - Database per service
   - 80+ tasks with priorities

6. Click "Generate Project"
7. All microservices created with proper structure!
```

### Example 2: Debug a NullPointerException

```
**Error in Console:**
java.lang.NullPointerException: Cannot invoke "String.length()" because "name" is null
    at UserService.validateUser(UserService.java:42)

**Actions:**
1. Notification appears automatically
2. Click "Analyze with AI"
3. Debug Dialog shows:

ROOT CAUSE:
The name parameter is null when validateUser() is called,
causing NPE when accessing name.length()

FIXED CODE:
```java
public boolean validateUser(String name) {
    if (name == null || name.trim().isEmpty()) {
        return false;
    }
    return name.length() >= 3;
}
```

CONFIDENCE: ⭐⭐⭐⭐⭐

4. Click "Apply Fix"
5. Code updated automatically
6. Recompilation: ✅ Success!
```

### Example 3: Fix Failing Test

```
**Test Failure:**
Test: testCalculateTotal FAILED
Expected: 100.0, but was: 90.0

**Using Debug Skill:**
1. Go to Skills tab
2. Select "Fix Test Failure"
3. Skill auto-detects failed test
4. Click "Execute"
5. AI analyzes test and implementation
6. Finds bug in discount calculation
7. Fixed code:
   Before: total = price - discount;
   After:  total = price * (1 - discount / 100);
8. Click "Apply Fix"
9. Test re-runs: ✅ PASSED
```

### Example 4: Optimize Slow Code

```
**Using Performance Debug Skill:**
1. Select slow method in editor
2. Go to Skills tab
3. Select "Debug Performance Issues"
4. Configure:
  - Check Memory: ON
  - Check CPU: ON
  - Check Algorithm: ON
5. Click "Execute"
6. AI identifies: Nested loops O(n²)
7. Suggests: Use HashSet for O(n) lookup
8. Shows benchmark: 1000ms → 10ms
9. Apply optimized code
10. Massive performance improvement!
```

### Example 5: Create Complete Spring Boot Project

```
1. Click "Create Project"
2. Configure:
  - Name: "demo-api"
  - Type: "Spring Boot REST API"
  - Build Tool: "Maven"
  - Java Version: "17"
  - Database: "PostgreSQL"
  - Security: "JWT"
3. Click "Generate"
4. AI creates:
  - pom.xml with all dependencies
  - Application.java with @SpringBootApplication
  - REST controllers
  - Service layer
  - Entity models
  - application.properties
5. Click "Yes" to open project
6. Project opens ready to run!
```

### Example 6: Generate Code in Existing Project

**In AI Chat:**
```
"Create a UserController with CRUD endpoints for User entity.
Include:
- GET /api/users - list all users
- GET /api/users/{id} - get user by id
- POST /api/users - create user
- PUT /api/users/{id} - update user
- DELETE /api/users/{id} - delete user

Use Spring Boot, JPA, and return JSON."
```

**Result:**
- `UserController.java` automatically created
- `User.java` entity generated
- `UserRepository.java` interface created
- `UserService.java` with business logic
- All saved to `src/main/java/...`

### Example 7: Use Template for Code Review

```
1. Go to Templates tab
2. Select "Code Review" → "Review Code"
3. Paste your code in the code variable
4. Specify focus area: "Security and performance"
5. Click "Use Template"
6. AI provides detailed review with suggestions
```

## ⚙️ Configuration Guide

### AI Model Settings

| Provider | API Key Required | Base URL | Best Models |
|----------|-----------------|----------|-------------|
| **Anthropic** | ✅ Yes | `https://api.anthropic.com/v1` | claude-3-5-sonnet-20241022 |
| **OpenAI** | ✅ Yes | `https://api.openai.com/v1` | gpt-4-turbo, gpt-4 |
| **Google Gemini** | ✅ Yes | `https://generativelanguage.googleapis.com/v1beta` | gemini-pro |
| **xAI Grok** | ✅ Yes | `https://api.x.ai/v1` | grok-beta |
| **DeepSeek** | ✅ Yes | `https://api.deepseek.com` | deepseek-coder |
| **Mistral** | ✅ Yes | `https://api.mistral.ai/v1` | mistral-large |
| **Cohere** | ✅ Yes | `https://api.cohere.ai/v1` | command |
| **Ollama** | ❌ No | `http://localhost:11434` | qwen:7b, codellama:13b |

### Generation Parameters

- **Temperature** (0.0 - 2.0)
  - `0.1` - Very deterministic (best for code generation)
  - `0.7` - Balanced (default, good for most tasks)
  - `1.5` - Creative (better for documentation, explanations)

- **Max Tokens** (100 - 32,000)
  - `2000` - Default (good for most code)
  - `4096` - Large files or multiple files
  - `8000+` - Complete project generation

- **Streaming**
  - `Enabled` - See response in real-time (recommended)
  - `Disabled` - Get complete response at once

### Debug Automation Settings

Access via: **Settings → AI Assistant → Debug Automation**

**General:**
- ☑ Enable automatic error detection

**Error Types to Detect:**
- ☑ Compilation errors
- ☑ Runtime exceptions
- ☑ Test failures

**Notification Behavior:**
- ● Show notification immediately (recommended)
- ○ Show notification after 3 seconds
- ○ Don't show notifications (manual only)

**Fix Application:**
- ☐ Auto-apply fixes (disabled by default - review first!)
- Maximum attempts: `3`

**Verification:**
- ☑ Recompile after applying fix
- ☑ Re-run tests after applying fix
- ☑ Show verification results

**Session Tracking:**
- ☑ Save debug sessions
- Session history limit: `50`

### Project Configuration Best Practices

1. **Project Folder**: Always use absolute paths
   - ✅ Good: `/Users/you/projects/myapp`
   - ✅ Good: `C:\Users\you\projects\myapp`
   - ❌ Bad: `./myapp` or `myapp`

2. **Naming Conventions**:
   - Group ID: Reverse domain (`com.company.product`)
   - Artifact ID: Lowercase with hyphens (`my-api`)
   - Package names: Lowercase (`com.company.product`)

3. **Build Tool Selection**:
   - Maven: Best for most projects, widely supported
   - Gradle: Better for complex builds, Android projects

## 🎯 Keyboard Shortcuts

| Action | Shortcut | Description |
|--------|----------|-------------|
| **Open AI Chat** | `Ctrl+Alt+A` | Quick access to AI Chat tab |
| **Browse Skills** | `Ctrl+Alt+S` | Open Skills tab |
| **Browse Templates** | `Ctrl+Alt+T` | Open Templates tab |
| **Manual Debug** | `Ctrl+Alt+D` | Open manual debug dialog |
| **Send Message** | `Ctrl+Enter` | Send message in chat |
| **Clear Chat** | `Ctrl+L` | Clear current conversation |
| **New Conversation** | `Ctrl+N` | Start fresh conversation |
| **New Plan** | `Ctrl+Shift+P` | Start new project plan |

## 📁 File Structure

```
.ai-conversations/               # Saved conversation history
├── 2024-02-16_143022.json      # Timestamped conversations
├── 2024-02-16_145531.json
└── ...

.ai-templates/                   # Custom template storage
├── custom-templates.json        # User-created templates
└── ...

.ai-plans/                       # Project plans (NEW!)
├── ecommerce-backend.json      # Saved project plans
├── microservices-platform.json
└── ...

.ai-skills/                      # Custom skills (NEW!)
├── debug-compilation-error.json
├── debug-runtime-exception.json
└── ...

Generated Projects/              # Your AI-generated projects
├── demo-api/
│   ├── pom.xml
│   ├── src/main/java/...
│   └── src/main/resources/...
└── ...
```

## 🔧 Advanced Features

### Project Planning Integration

Plans automatically sync with Project Creation:

```
Planning Tab               Project Creation
↓                            ↓
Answer Questions    →    Config Auto-filled
↓                            ↓
Generate Plan       →    Click Generate
↓                            ↓
Click "Generate     →    Project Created
Project"                with Perfect Structure
```

### Debug Session Tracking

View your debugging statistics:

```java
DebugAssistantService service = project.getService(DebugAssistantService.class);
DebugStatistics stats = service.getStatistics();

// Results:
- Total Sessions: 45
- Success Rate: 88.9%
- First Attempt Success: 76.2%
- Average Attempts: 1.3
```

Export debug reports:
```
1. Complete debugging session
2. Click "Export Report"
3. Markdown file includes:
   - Error information
   - All fix attempts
   - Root cause analysis
   - Prevention tips
   - Session timeline
```

### Debug Skills

**Available Skills:**
1. **Fix Compilation Error** - Auto-detects and fixes syntax errors
2. **Debug Runtime Exception** - Analyzes stack traces and fixes crashes
3. **Fix Test Failure** - Makes failing tests pass
4. **Debug Performance Issues** - Optimizes slow code
5. **Universal Debugger** - General-purpose debugging

**Skill Parameters:**
- Auto-detect vs manual input
- Analysis depth (Quick/Detailed/Comprehensive)
- Auto-apply fixes
- Verification options
- Max attempts

### Custom Templates

Create your own reusable templates:

```json
{
  "id": "my-api-template",
  "name": "Create Microservice API",
  "category": "Custom",
  "description": "Generate a complete microservice with API endpoints",
  "template": "Create a {service_name} microservice with {database} database.\n\nEndpoints:\n{endpoints}\n\nInclude:\n- DTOs\n- Service layer\n- Repository\n- Exception handling\n- API documentation",
  "variables": ["service_name", "database", "endpoints"],
  "tags": ["microservice", "api", "custom"]
}
```

### Conversation Export

Export conversations to Markdown for:
- Documentation
- Knowledge sharing
- Code reviews
- Training materials

### Code Extraction Patterns

The plugin recognizes multiple filename patterns:

```
Pattern 1: ```filename: path/to/File.java
Pattern 2: ```java
           // filename: path/to/File.java
Pattern 3: **path/to/File.java**
           ```java
Pattern 4: File: path/to/File.java
           ```java
Pattern 5: path/to/File.java:
           ```java
```

## 🐛 Troubleshooting

### Issue: Debug Dialog Not Appearing

**Cause:** Debug Assistant disabled  
**Solution:**
1. Go to Settings → AI Assistant → Debug Automation
2. Check "Enable automatic error detection"
3. Restart IDE

### Issue: pom.xml Not Generated

**Cause:** AI model not following format  
**Solution:**
1. Use Claude 3.5 or GPT-4 (better at following instructions)
2. Add explicit instruction: "Generate pom.xml as first file"
3. Lower temperature to 0.1

### Issue: Fix Not Applied

**Cause:** File not writable or PSI context unavailable  
**Solution:**
1. Check file permissions
2. Try copying fix manually
3. Check IntelliJ logs for WriteAction errors

### Issue: Planning Questions Not Appearing

**Cause:** Not clicking "New Plan" button  
**Solution:**
1. Click "Planning" tab
2. Click "New Plan" button (not just the tab)
3. Select project type

### Issue: Files Saved to Wrong Location

**Check console output for actual paths:**
```
✓ Saved: /full/path/to/file.ext (type)
```

**Common causes:**
- Project folder not configured
- AI used absolute paths (starting with `/`)

**Solution:** Configure project folder before generating

### Issue: "Open Project" Dialog Doesn't Appear

**Cause:** Using "Send Request" instead of "Generate Project"  
**Solution:** Use the **Generate Project** button for complete projects

### Issue: API Connection Failed

**Check:**
1. API key is correct
2. Internet connection
3. Provider's service status
4. Base URL is correct

**For Ollama:**
1. Ensure Ollama is running: `ollama list`
2. Model is pulled: `ollama pull qwen:7b`
3. Port 11434 is accessible

### Issue: Skill Not Executing

**Cause:** Missing parameters or context  
**Solution:**
1. Check skill requires selection (if applicable)
2. Fill required parameters
3. Check skill applicability conditions

## 📊 Best Practices

### For Project Planning:

1. **Be Specific in Answers**
   ```
   ❌ "A web app"
   ✅ "A full-stack e-commerce platform with user authentication,
       product catalog, shopping cart, payment integration (Stripe),
       and admin dashboard. Target: 10,000 concurrent users."
   ```

2. **Think About Scale**
  - Mention expected load
  - Specify team size accurately
  - Be realistic about timeline

3. **Consider Future Growth**
  - Plan for scalability
  - Think about maintenance
  - Consider technical debt

### For Debugging:

1. **Review Before Applying**
  - Always check the fix explanation
  - Verify confidence rating (aim for ⭐⭐⭐⭐+)
  - Read prevention tips

2. **Use Appropriate Skills**
  - Compilation error → Fix Compilation Error
  - Runtime crash → Debug Runtime Exception
  - Test failing → Fix Test Failure
  - Code slow → Debug Performance Issues
  - Not sure → Universal Debugger

3. **Track Your Success**
  - Export debug reports
  - Review failed fixes
  - Learn from prevention tips

### For Best Code Generation:

1. **Be Specific**
   ```
   ❌ "Create a REST API"
   ✅ "Create a Spring Boot REST API with User CRUD endpoints,
       JWT authentication, and PostgreSQL database"
   ```

2. **Use Planning First** for complex projects

3. **Use Templates** for consistent results

4. **Lower Temperature** (0.1-0.3) for code generation

5. **Use Better Models**
  - Claude 3.5 Sonnet - Excellent for complex projects & debugging
  - GPT-4 Turbo - Great for code generation
  - Avoid GPT-3.5 for project scaffolding

6. **Include Context** for follow-up requests

### For Project Organization:

1. Create separate folders for different projects
2. Use meaningful project names
3. Follow standard package naming conventions
4. Configure build tool settings accurately

## 🤝 Contributing

Contributions are welcome! Please feel free to submit a Pull Request.

### Development Setup

```bash
# Clone repository
git clone https://github.com/yourusername/kuai-project-ai-plugin.git
cd kuai-project-ai-plugin

# Build plugin
./gradlew buildPlugin

# Run in IDE sandbox
./gradlew runIde

# Run tests
./gradlew test
```

## 📄 License

This project is licensed under the Apache 2.0 License - see the [LICENSE](LICENSE) file for details.

## 🙏 Acknowledgments

- [Anthropic](https://anthropic.com) for Claude API
- [OpenAI](https://openai.com) for GPT models
- [Google](https://ai.google.dev/) for Gemini API
- [xAI](https://x.ai) for Grok API
- [DeepSeek](https://deepseek.com) for DeepSeek Coder
- [Mistral AI](https://mistral.ai) for Mistral models
- [Cohere](https://cohere.ai) for Command models
- [Ollama](https://ollama.ai) for local model runtime
- [JetBrains](https://www.jetbrains.com/) for IntelliJ Platform SDK

## 📞 Support

- **Issues**: [GitHub Issues](https://github.com/yourusername/kuai-project-ai-plugin/issues)
- **Discussions**: [GitHub Discussions](https://github.com/yourusername/kuai-project-ai-plugin/discussions)

## 🗺️ Roadmap

### Upcoming Features

- [ ] GitHub Copilot integration
- [ ] Multi-file refactoring
- [ ] Code diff preview before saving
- [ ] Project templates marketplace
- [ ] Team collaboration features
- [ ] Plugin settings sync
- [ ] Support for more languages (Kotlin, Scala, Groovy)
- [ ] Integration with CI/CD pipelines
- [ ] Code quality analysis
- [ ] Automated testing generation
- [ ] AI-powered code reviews in pull requests
- [ ] Performance profiling integration
- [ ] Security vulnerability scanning
- [ ] Collaborative debugging sessions
- [ ] Learning mode with tutorials

## 📈 Changelog

### Version 5.0.0 (Latest - 2025)
- ✨ **NEW: Interactive Project Planning** - AI-guided Q&A planning across 6 phases
- ✨ **NEW: Debug Automation** - Automatic error detection and AI-powered fixes
- ✨ **NEW: Debug Skills** - 5 specialized debugging skills
- ✨ **NEW: Skills System** - Browse and execute AI capabilities
- ✨ Added Planning tab with comprehensive plan generation
- ✨ Added one-click fix application with verification
- ✨ Added debug session tracking and statistics
- ✨ Added plan export to Markdown
- ✨ Plan-to-project generation workflow
- 🐛 Fixed compilation error detection
- 🐛 Fixed parameter handling in skills
- 📚 Comprehensive debug automation documentation
- 📚 Project planning user guides

### Version 4.0.0
- ✨ Added multi-provider AI support (8 providers)
- ✨ Implemented conversation history management
- ✨ Added 18 built-in prompt templates
- ✨ Automatic code extraction and file saving
- ✨ Complete configuration dialog with 3 tabs
- ✨ Project auto-opening after generation
- ✨ 400px width optimization for UI
- 🐛 Fixed pom.xml generation issues
- 🐛 Fixed file location bugs
- 📚 Comprehensive documentation

---

**Made with ❤️ for developers who want to code faster with AI**

*Star ⭐ this project if you find it helpful!*