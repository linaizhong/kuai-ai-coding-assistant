package com.kuai.project.ai.services;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Enhanced utility class to extract code files from AI responses
 * Supports: java, xml, properties, yml, yaml, sh, bat, sql, js, jsx, ts, tsx, vue, 
 *           c, h, cpp, hpp, py, rb, go, rs, kt, swift, php, html, css, scss, json, md
 */
public class EnhancedCodeExtractor {
    
    /**
     * File type detection mappings
     */
    private static final Map<String, String> FILE_TYPE_PATTERNS = new HashMap<>();
    
    static {
        // Java ecosystem
        FILE_TYPE_PATTERNS.put("java", "\\b(public|private|protected)?\\s*(class|interface|enum|record)\\s+\\w+");
        FILE_TYPE_PATTERNS.put("xml", "<\\?xml|<project|<beans|<web-app|<configuration");
        FILE_TYPE_PATTERNS.put("properties", "^[\\w.]+\\s*=");
        FILE_TYPE_PATTERNS.put("yml", "^\\w+:\\s*$|^\\s+-\\s+\\w+");
        FILE_TYPE_PATTERNS.put("yaml", "^\\w+:\\s*$|^\\s+-\\s+\\w+");
        
        // Scripts
        FILE_TYPE_PATTERNS.put("sh", "^#!/bin/(ba)?sh|^\\s*#.*bash");
        FILE_TYPE_PATTERNS.put("bat", "^@echo\\s+off|^REM\\s|^::");
        FILE_TYPE_PATTERNS.put("ps1", "^#.*PowerShell|\\$\\w+\\s*=");
        
        // Database
        FILE_TYPE_PATTERNS.put("sql", "\\b(SELECT|INSERT|UPDATE|DELETE|CREATE|ALTER|DROP)\\b");
        
        // JavaScript/TypeScript ecosystem
        FILE_TYPE_PATTERNS.put("js", "\\b(function|const|let|var|import|export|require)\\b");
        FILE_TYPE_PATTERNS.put("jsx", "\\b(import\\s+React|export\\s+default|<\\w+|className=)");
        FILE_TYPE_PATTERNS.put("ts", "\\b(interface|type|enum)\\s+\\w+|:\\s*(string|number|boolean)");
        FILE_TYPE_PATTERNS.put("tsx", "\\b(import\\s+React|interface\\s+\\w+Props|<\\w+)");
        FILE_TYPE_PATTERNS.put("vue", "<template>|<script>|<style.*scoped");
        FILE_TYPE_PATTERNS.put("json", "^\\s*\\{|^\\s*\\[");
        
        // C/C++
        FILE_TYPE_PATTERNS.put("c", "#include\\s*<|\\bint\\s+main\\s*\\(");
        FILE_TYPE_PATTERNS.put("h", "#ifndef\\s+\\w+|#define\\s+\\w+|#pragma\\s+once");
        FILE_TYPE_PATTERNS.put("cpp", "#include\\s*<iostream>|\\bnamespace\\s+\\w+|\\bclass\\s+\\w+");
        FILE_TYPE_PATTERNS.put("hpp", "#ifndef\\s+\\w+|#pragma\\s+once|\\btemplate\\s*<");
        
        // Other languages
        FILE_TYPE_PATTERNS.put("py", "^import\\s+\\w+|^from\\s+\\w+|^def\\s+\\w+|^class\\s+\\w+");
        FILE_TYPE_PATTERNS.put("rb", "^require|^class\\s+\\w+|^def\\s+\\w+|^module\\s+\\w+");
        FILE_TYPE_PATTERNS.put("go", "^package\\s+\\w+|^import\\s+|^func\\s+\\w+");
        FILE_TYPE_PATTERNS.put("rs", "^fn\\s+\\w+|^pub\\s+|^use\\s+\\w+|^struct\\s+\\w+");
        FILE_TYPE_PATTERNS.put("kt", "^package\\s+\\w+|^fun\\s+\\w+|^class\\s+\\w+|^val\\s+\\w+");
        FILE_TYPE_PATTERNS.put("swift", "^import\\s+\\w+|^func\\s+\\w+|^class\\s+\\w+|^struct\\s+\\w+");
        FILE_TYPE_PATTERNS.put("php", "<\\?php|namespace\\s+\\w+|\\bfunction\\s+\\w+");
        
        // Web
        FILE_TYPE_PATTERNS.put("html", "<!DOCTYPE|<html|<head|<body");
        FILE_TYPE_PATTERNS.put("css", "\\{[^}]*\\}|@media|@import");
        FILE_TYPE_PATTERNS.put("scss", "\\$\\w+:|@mixin|@include|@extend");
        FILE_TYPE_PATTERNS.put("md", "^#{1,6}\\s+|^\\*\\*|^```");
    }

    /** Known filenames with no extension that should be treated as files */
    private static final java.util.Set<String> KNOWN_NO_EXT_FILENAMES =
        new java.util.HashSet<>(java.util.Arrays.asList(
            "gitignore", "dockerfile", "makefile", "procfile",
            "jenkinsfile", "vagrantfile", "gemfile", "rakefile",
            "brewfile", ".gitignore", ".dockerignore"
        ));
    
    /**
     * Represents a single code file extracted from the response
     */
    public static class CodeFile {
        private final String filename;
        private final String content;
        private final String fileType;
        
        public CodeFile(String filename, String content) {
            this.filename = filename;
            this.content = content;
            this.fileType = extractFileExtension(filename);
        }
        
        public CodeFile(String filename, String content, String fileType) {
            this.filename = filename;
            this.content = content;
            this.fileType = fileType;
        }
        
        public String getFilename() {
            return filename;
        }
        
        public String getContent() {
            return content;
        }
        
        public String getFileType() {
            return fileType;
        }
        
        private static String extractFileExtension(String filename) {
            int lastDot = filename.lastIndexOf('.');
            if (lastDot > 0 && lastDot < filename.length() - 1) {
                return filename.substring(lastDot + 1).toLowerCase();
            }
            return "txt";
        }
    }
    
    /**
     * Returns true if the token after ``` is a filename, not a bare language name.
     */
    private static boolean isFilenameToken(String token) {
        if (token == null || token.isEmpty()) return false;
        if (token.contains("/") || token.contains("\\")) return true;
        if (token.contains(".")) return true;
        return KNOWN_NO_EXT_FILENAMES.contains(token.toLowerCase());
    }

    /**
     * Extract code files from AI response with enhanced pattern matching
     */
    public static List<CodeFile> extractCodeFiles(String response) {
        List<CodeFile> files = new ArrayList<>();
        
        if (response == null || response.trim().isEmpty()) {
            return files;
        }
        
        // Pattern 0: ```filename\ncontent\n```
        // Handles the most common AI format where filename is placed directly
        // after the opening backticks (e.g. ```build.gradle, ```src/Main.java)
        // Must run FIRST so named files are captured before typed-block fallbacks.
        Pattern pattern0 = Pattern.compile(
            "```([^\\s`][^\\n`]*)\\n([\\s\\S]*?)```",
            Pattern.MULTILINE
        );
        Matcher matcher0 = pattern0.matcher(response);
        while (matcher0.find()) {
            String token = matcher0.group(1).trim();
            String fileContent = matcher0.group(2).trim();
            if (!isFilenameToken(token) || fileContent.isEmpty()) continue;
            final String fn = token;
            boolean isDuplicate = files.stream()
                .anyMatch(f -> f.getFilename().equals(fn) || f.getContent().equals(fileContent));
            if (!isDuplicate) {
                files.add(new CodeFile(token, fileContent));
            }
        }

        // Pattern 1: ```filename: path/to/file.ext
        Pattern pattern1 = Pattern.compile(
            "```filename:\\s*([^\\n]+)\\n([\\s\\S]*?)```",
            Pattern.MULTILINE
        );
        extractWithPattern(response, pattern1, files, 1, 2);
        
        // Pattern 2: ```language\n// filename: path/to/file.ext
        Pattern pattern2 = Pattern.compile(
            "```(?:\\w+)?\\n(?://|#|<!--|/\\*)?\\s*(?:filename|File|PATH|Filename):\\s*([^\\n]+?)(?:-->|\\*/)?\\n([\\s\\S]*?)```",
            Pattern.MULTILINE | Pattern.CASE_INSENSITIVE
        );
        extractWithPattern(response, pattern2, files, 1, 2);
        
        // Pattern 3: **path/to/file.ext**\n```
        Pattern pattern3 = Pattern.compile(
            "\\*\\*([^*]+?\\.\\w+)\\*\\*\\s*\\n```(?:\\w+)?\\n([\\s\\S]*?)```",
            Pattern.MULTILINE
        );
        extractWithPattern(response, pattern3, files, 1, 2);
        
        // Pattern 4: File: path/to/file.ext\n```
        Pattern pattern4 = Pattern.compile(
            "(?:File|Filename|Path):\\s*`?([^`\\n]+\\.\\w+)`?\\s*\\n```(?:\\w+)?\\n([\\s\\S]*?)```",
            Pattern.MULTILINE | Pattern.CASE_INSENSITIVE
        );
        extractWithPattern(response, pattern4, files, 1, 2);
        
        // Pattern 5: ### path/to/file.ext\n```
        Pattern pattern5 = Pattern.compile(
            "###?\\s+([^\\n]+?\\.\\w+)\\s*\\n```(?:\\w+)?\\n([\\s\\S]*?)```",
            Pattern.MULTILINE
        );
        extractWithPattern(response, pattern5, files, 1, 2);
        
        // Pattern 6: path/to/file.ext:\n```language
        Pattern pattern6 = Pattern.compile(
            "([\\w/.-]+\\.\\w+):\\s*\\n```(?:\\w+)?\\n([\\s\\S]*?)```",
            Pattern.MULTILINE
        );
        extractWithPattern(response, pattern6, files, 1, 2);
        
        // Pattern 6b: ```language: filename (HANDLES AI's NON-STANDARD FORMAT)
        // Matches: ```pom.xml: pom.xml or ```java: src/main/File.java
        // This is a non-standard format but some AI models generate it
        Pattern pattern6b = Pattern.compile(
            "```[\\w.-]+:\\s*([^\\n]+)\\n([\\s\\S]*?)```",
            Pattern.MULTILINE
        );
        extractWithPattern(response, pattern6b, files, 1, 2);
        
        // Pattern 6c: ```language filename (space separator, no colon)
        // Matches: ```xml pom.xml or ```java Main.java
        Pattern pattern6c = Pattern.compile(
            "```([\\w.-]+)\\s+([\\w/.-]+\\.\\w+)\\n([\\s\\S]*?)```",
            Pattern.MULTILINE
        );
        extractWithLanguageAndPath(response, pattern6c, files);
        
        // Pattern 7: ```language path/to/file.ext
        Pattern pattern7 = Pattern.compile(
            "```(\\w+)\\s+([\\w/.-]+\\.\\w+)\\n([\\s\\S]*?)```",
            Pattern.MULTILINE
        );
        extractWithLanguageAndPath(response, pattern7, files);
        
        // Extract typed code blocks (with language specifier)
        extractTypedCodeBlocks(response, files);
        
        return files;
    }
    
    /**
     * Helper method to extract files using a specific pattern
     */
    private static void extractWithPattern(String response, Pattern pattern, List<CodeFile> files, 
                                          int filenameGroup, int contentGroup) {
        Matcher matcher = pattern.matcher(response);
        
        while (matcher.find()) {
            String filename = matcher.group(filenameGroup).trim();
            String content = matcher.group(contentGroup).trim();
            
            // Clean up the filename
            filename = filename.replaceAll("[*`]", "").trim();
            
            if (filename.isEmpty() || content.isEmpty()) {
                continue;
            }
            
            // Skip if it looks like a section header
            if (!filename.contains("/") && !filename.contains(".") && !filename.contains("\\")) {
                continue;
            }
            
            final String finalFilename = filename;
            
            // Check for duplicates
            boolean isDuplicate = files.stream()
                .anyMatch(f -> f.getFilename().equals(finalFilename) || f.getContent().equals(content));
            
            if (!isDuplicate) {
                files.add(new CodeFile(filename, content));
            }
        }
    }
    
    /**
     * Extract with both language and path
     */
    private static void extractWithLanguageAndPath(String response, Pattern pattern, List<CodeFile> files) {
        Matcher matcher = pattern.matcher(response);
        
        while (matcher.find()) {
            String language = matcher.group(1).trim();
            String filename = matcher.group(2).trim();
            String content = matcher.group(3).trim();
            
            if (content.isEmpty()) {
                continue;
            }
            
            final String finalFilename = filename;
            boolean isDuplicate = files.stream()
                .anyMatch(f -> f.getFilename().equals(finalFilename) || f.getContent().equals(content));
            
            if (!isDuplicate) {
                files.add(new CodeFile(filename, content, language));
            }
        }
    }
    
    /**
     * Extract typed code blocks and infer filenames
     */
    private static void extractTypedCodeBlocks(String response, List<CodeFile> files) {
        // Pattern for code blocks with language specifier
        Pattern pattern = Pattern.compile(
            "```(\\w+)\\n([\\s\\S]*?)```",
            Pattern.MULTILINE
        );
        
        Matcher matcher = pattern.matcher(response);
        Map<String, Integer> typeCounters = new HashMap<>();
        
        while (matcher.find()) {
            String language = matcher.group(1).toLowerCase();
            String content = matcher.group(2).trim();
            
            if (content.isEmpty()) {
                continue;
            }
            
            // Skip if already extracted
            boolean alreadyExtracted = files.stream()
                .anyMatch(f -> f.getContent().equals(content));
            
            if (alreadyExtracted) {
                continue;
            }
            
            // Generate appropriate filename based on language and content
            String filename = generateFilename(language, content, typeCounters);
            
            if (filename != null) {
                files.add(new CodeFile(filename, content, language));
            }
        }
    }
    
    /**
     * Generate intelligent filename based on language and content
     */
    private static String generateFilename(String language, String content, Map<String, Integer> counters) {
        String filename = null;
        
        switch (language.toLowerCase()) {
            case "java":
                String className = extractClassName(content);
                String packageName = extractPackageName(content);
                if (!className.isEmpty()) {
                    // Determine if it's a test file
                    boolean isTest = className.endsWith("Test") || className.endsWith("Tests") ||
                                   content.contains("@Test") || content.contains("import org.junit");
                    String srcPath = isTest ? "src/test/java/" : "src/main/java/";
                    
                    if (!packageName.isEmpty()) {
                        filename = srcPath + packageName.replace('.', '/') + "/" + className + ".java";
                    } else {
                        filename = className + ".java";
                    }
                } else {
                    filename = "JavaClass" + getCounter(counters, "java") + ".java";
                }
                break;
                
            case "xml":
                // Smart detection for common XML file types
                if (content.contains("<project") && content.contains("maven.apache.org/POM")) {
                    filename = "pom.xml";
                } else if (content.contains("<project") && content.contains("gradle")) {
                    filename = "build.gradle";  
                } else if (content.contains("<beans") || content.contains("<context:") || content.contains("springframework")) {
                    filename = "applicationContext.xml";
                } else if (content.contains("<web-app")) {
                    filename = "web.xml";
                } else if (content.contains("<persistence")) {
                    filename = "persistence.xml";
                } else if (content.contains("<configuration") && content.contains("logback")) {
                    filename = "logback.xml";
                } else if (content.contains("<configuration") && content.contains("log4j")) {
                    filename = "log4j2.xml";
                } else if (content.contains("<settings") && content.contains("maven")) {
                    filename = "settings.xml";
                } else {
                    filename = "config" + getCounter(counters, "xml") + ".xml";
                }
                break;
                
            case "properties":
                if (content.contains("spring.")) {
                    filename = "application.properties";
                } else {
                    filename = "config" + getCounter(counters, "properties") + ".properties";
                }
                break;
                
            case "yml":
            case "yaml":
                if (content.contains("spring:")) {
                    filename = "application.yml";
                } else if (content.contains("version:") && content.contains("services:")) {
                    filename = "docker-compose.yml";
                } else {
                    filename = "config" + getCounter(counters, "yml") + ".yml";
                }
                break;
                
            case "sql":
                if (content.toUpperCase().contains("CREATE TABLE")) {
                    filename = "schema" + getCounter(counters, "sql") + ".sql";
                } else if (content.toUpperCase().contains("INSERT INTO")) {
                    filename = "data" + getCounter(counters, "sql") + ".sql";
                } else {
                    filename = "query" + getCounter(counters, "sql") + ".sql";
                }
                break;
                
            case "sh":
            case "bash":
                if (content.contains("#!/bin/bash") || content.contains("#!/bin/sh")) {
                    filename = "script" + getCounter(counters, "sh") + ".sh";
                } else {
                    filename = "commands" + getCounter(counters, "sh") + ".sh";
                }
                break;
                
            case "bat":
            case "cmd":
                filename = "script" + getCounter(counters, "bat") + ".bat";
                break;
                
            case "ps1":
            case "powershell":
                filename = "script" + getCounter(counters, "ps1") + ".ps1";
                break;
                
            case "js":
            case "javascript":
                String jsName = extractJavaScriptName(content);
                filename = !jsName.isEmpty() ? jsName + ".js" : "script" + getCounter(counters, "js") + ".js";
                break;
                
            case "jsx":
                String jsxName = extractReactComponentName(content);
                filename = !jsxName.isEmpty() ? jsxName + ".jsx" : "Component" + getCounter(counters, "jsx") + ".jsx";
                break;
                
            case "ts":
            case "typescript":
                String tsName = extractTypeScriptName(content);
                filename = !tsName.isEmpty() ? tsName + ".ts" : "module" + getCounter(counters, "ts") + ".ts";
                break;
                
            case "tsx":
                String tsxName = extractReactComponentName(content);
                filename = !tsxName.isEmpty() ? tsxName + ".tsx" : "Component" + getCounter(counters, "tsx") + ".tsx";
                break;
                
            case "vue":
                String vueName = extractVueComponentName(content);
                filename = !vueName.isEmpty() ? vueName + ".vue" : "Component" + getCounter(counters, "vue") + ".vue";
                break;
                
            case "c":
                if (content.contains("int main")) {
                    filename = "main.c";
                } else {
                    filename = "file" + getCounter(counters, "c") + ".c";
                }
                break;
                
            case "h":
            case "header":
                filename = "header" + getCounter(counters, "h") + ".h";
                break;
                
            case "cpp":
            case "c++":
            case "cxx":
                if (content.contains("int main")) {
                    filename = "main.cpp";
                } else {
                    filename = "file" + getCounter(counters, "cpp") + ".cpp";
                }
                break;
                
            case "hpp":
            case "hxx":
                filename = "header" + getCounter(counters, "hpp") + ".hpp";
                break;
                
            case "py":
            case "python":
                String pyName = extractPythonName(content);
                filename = !pyName.isEmpty() ? pyName + ".py" : "script" + getCounter(counters, "py") + ".py";
                break;
                
            case "rb":
            case "ruby":
                filename = "script" + getCounter(counters, "rb") + ".rb";
                break;
                
            case "go":
            case "golang":
                String goName = extractGoPackageName(content);
                filename = !goName.isEmpty() ? goName + ".go" : "main.go";
                break;
                
            case "rs":
            case "rust":
                filename = "main.rs";
                break;
                
            case "kt":
            case "kotlin":
                String ktName = extractKotlinClassName(content);
                filename = !ktName.isEmpty() ? ktName + ".kt" : "Main.kt";
                break;
                
            case "swift":
                filename = "File" + getCounter(counters, "swift") + ".swift";
                break;
                
            case "php":
                filename = "script" + getCounter(counters, "php") + ".php";
                break;
                
            case "html":
                filename = "index.html";
                break;
                
            case "css":
                filename = "styles.css";
                break;
                
            case "scss":
            case "sass":
                filename = "styles." + language;
                break;
                
            case "json":
                if (content.contains("\"name\":") && content.contains("\"version\":")) {
                    filename = "package.json";
                } else {
                    filename = "data" + getCounter(counters, "json") + ".json";
                }
                break;
                
            case "md":
            case "markdown":
                filename = "README.md";
                break;
                
            default:
                // Try to detect file type from content
                filename = detectFileTypeFromContent(content, counters);
                break;
        }
        
        return filename;
    }
    
    /**
     * Extract package name from Java code
     */
    private static String extractPackageName(String content) {
        Pattern packagePattern = Pattern.compile("package\\s+([a-zA-Z0-9_.]+)\\s*;");
        Matcher matcher = packagePattern.matcher(content);
        if (matcher.find()) {
            return matcher.group(1).trim();
        }
        return "";
    }
    
    /**
     * Extract class name from Java code
     */
    private static String extractClassName(String content) {
        Pattern classPattern = Pattern.compile(
            "(?:public|protected|private|)\\s+(?:class|interface|enum|record)\\s+([a-zA-Z0-9_]+)"
        );
        Matcher matcher = classPattern.matcher(content);
        if (matcher.find()) {
            return matcher.group(1).trim();
        }
        return "";
    }
    
    /**
     * Extract JavaScript function/module name
     */
    private static String extractJavaScriptName(String content) {
        // Try to find export default or main function
        Pattern patterns[] = {
            Pattern.compile("export\\s+default\\s+function\\s+([a-zA-Z0-9_]+)"),
            Pattern.compile("function\\s+([a-zA-Z0-9_]+)\\s*\\("),
            Pattern.compile("const\\s+([a-zA-Z0-9_]+)\\s*=")
        };
        
        for (Pattern pattern : patterns) {
            Matcher matcher = pattern.matcher(content);
            if (matcher.find()) {
                return matcher.group(1);
            }
        }
        return "";
    }
    
    /**
     * Extract React component name
     */
    private static String extractReactComponentName(String content) {
        Pattern patterns[] = {
            Pattern.compile("function\\s+([A-Z][a-zA-Z0-9_]+)\\s*\\("),
            Pattern.compile("const\\s+([A-Z][a-zA-Z0-9_]+)\\s*[=:]"),
            Pattern.compile("class\\s+([A-Z][a-zA-Z0-9_]+)\\s+extends"),
            Pattern.compile("export\\s+default\\s+([A-Z][a-zA-Z0-9_]+)")
        };
        
        for (Pattern pattern : patterns) {
            Matcher matcher = pattern.matcher(content);
            if (matcher.find()) {
                return matcher.group(1);
            }
        }
        return "";
    }
    
    /**
     * Extract TypeScript interface/class name
     */
    private static String extractTypeScriptName(String content) {
        Pattern patterns[] = {
            Pattern.compile("export\\s+(?:default\\s+)?(?:class|interface)\\s+([a-zA-Z0-9_]+)"),
            Pattern.compile("(?:class|interface)\\s+([a-zA-Z0-9_]+)"),
            Pattern.compile("export\\s+function\\s+([a-zA-Z0-9_]+)")
        };
        
        for (Pattern pattern : patterns) {
            Matcher matcher = pattern.matcher(content);
            if (matcher.find()) {
                return matcher.group(1);
            }
        }
        return "";
    }
    
    /**
     * Extract Vue component name from template
     */
    private static String extractVueComponentName(String content) {
        Pattern pattern = Pattern.compile("name:\\s*['\"]([a-zA-Z0-9_-]+)['\"]");
        Matcher matcher = pattern.matcher(content);
        if (matcher.find()) {
            return matcher.group(1);
        }
        return "";
    }
    
    /**
     * Extract Python class/module name
     */
    private static String extractPythonName(String content) {
        Pattern patterns[] = {
            Pattern.compile("class\\s+([a-zA-Z0-9_]+)\\s*[:(]"),
            Pattern.compile("def\\s+([a-zA-Z0-9_]+)\\s*\\(")
        };
        
        for (Pattern pattern : patterns) {
            Matcher matcher = pattern.matcher(content);
            if (matcher.find()) {
                String name = matcher.group(1);
                if (!name.equals("main") && !name.equals("__init__")) {
                    return name;
                }
            }
        }
        return "";
    }
    
    /**
     * Extract Go package name
     */
    private static String extractGoPackageName(String content) {
        Pattern pattern = Pattern.compile("package\\s+([a-zA-Z0-9_]+)");
        Matcher matcher = pattern.matcher(content);
        if (matcher.find()) {
            return matcher.group(1);
        }
        return "";
    }
    
    /**
     * Extract Kotlin class name
     */
    private static String extractKotlinClassName(String content) {
        Pattern patterns[] = {
            Pattern.compile("class\\s+([a-zA-Z0-9_]+)"),
            Pattern.compile("object\\s+([a-zA-Z0-9_]+)"),
            Pattern.compile("interface\\s+([a-zA-Z0-9_]+)")
        };
        
        for (Pattern pattern : patterns) {
            Matcher matcher = pattern.matcher(content);
            if (matcher.find()) {
                return matcher.group(1);
            }
        }
        return "";
    }
    
    /**
     * Detect file type from content patterns
     */
    private static String detectFileTypeFromContent(String content, Map<String, Integer> counters) {
        for (Map.Entry<String, String> entry : FILE_TYPE_PATTERNS.entrySet()) {
            Pattern pattern = Pattern.compile(entry.getValue(), Pattern.MULTILINE | Pattern.CASE_INSENSITIVE);
            if (pattern.matcher(content).find()) {
                String ext = entry.getKey();
                return "file" + getCounter(counters, ext) + "." + ext;
            }
        }
        return "code" + getCounter(counters, "txt") + ".txt";
    }
    
    /**
     * Get and increment counter for file type
     */
    private static int getCounter(Map<String, Integer> counters, String type) {
        int count = counters.getOrDefault(type, 1);
        counters.put(type, count + 1);
        return count;
    }
    
    /**
     * Save extracted files to the specified project folder
     */
    public static int saveFilesToFolder(String projectFolder, List<CodeFile> files) throws IOException {
        if (projectFolder == null || projectFolder.trim().isEmpty()) {
            throw new IOException("Project folder path is empty");
        }
        
        File baseDir = new File(projectFolder);
        if (!baseDir.exists()) {
            if (!baseDir.mkdirs()) {
                throw new IOException("Failed to create project folder: " + projectFolder);
            }
        }
        
        int savedCount = 0;
        
        for (CodeFile file : files) {
            try {
                Path filePath = Paths.get(projectFolder, file.getFilename());
                
                // Create parent directories
                File parentDir = filePath.getParent().toFile();
                if (parentDir != null && !parentDir.exists()) {
                    if (!parentDir.mkdirs()) {
                        System.err.println("Failed to create directory: " + parentDir.getAbsolutePath());
                        continue;
                    }
                }
                
                // Write file content
                try (FileWriter writer = new FileWriter(filePath.toFile())) {
                    writer.write(file.getContent());
                    savedCount++;
                    System.out.println("✓ Saved: " + filePath.toAbsolutePath() + " (" + file.getFileType() + ")");
                }
                
            } catch (IOException e) {
                System.err.println("✗ Failed to save " + file.getFilename() + ": " + e.getMessage());
            }
        }
        
        return savedCount;
    }
    
    /**
     * Generate a detailed summary of extracted files
     */
    public static String generateSummary(List<CodeFile> files, int savedCount) {
        StringBuilder summary = new StringBuilder();
        summary.append("\n╔════════════════════════════════════════════╗\n");
        summary.append("║     Code Extraction Summary                ║\n");
        summary.append("╚════════════════════════════════════════════╝\n\n");
        summary.append("📊 Found: ").append(files.size()).append(" code file(s)\n");
        summary.append("💾 Saved: ").append(savedCount).append(" file(s)\n\n");
        
        if (!files.isEmpty()) {
            // Group files by type
            Map<String, List<String>> filesByType = new HashMap<>();
            for (CodeFile file : files) {
                filesByType.computeIfAbsent(file.getFileType(), k -> new ArrayList<>())
                    .add(file.getFilename());
            }
            
            summary.append("📁 Files by type:\n");
            filesByType.forEach((type, fileList) -> {
                summary.append("  ").append(type.toUpperCase()).append(" (").append(fileList.size()).append("):\n");
                fileList.forEach(filename -> summary.append("    • ").append(filename).append("\n"));
            });
        } else {
            summary.append("⚠️  No code files detected.\n");
            summary.append("    Make sure the AI response includes properly formatted code blocks.\n");
        }
        
        return summary.toString();
    }
}