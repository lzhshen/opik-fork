package com.opik.enterprise.workspace.north.remote;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Reads the Opik backend sources in this repository (read only) the way JAX-RS sees them: every resource method under
 * {@code /v1/private}, with its full path template, HTTP method and declared {@code @RequiredPermissions}, following
 * sub-resource locators. Also reads the permission names of {@code WorkspaceUserPermission}.
 */
final class OpikBaselineScanner {

    static final Path OPIK_SOURCES = Path.of("../../apps/opik-backend/src/main/java/com/comet/opik");

    private static final Pattern PATH = Pattern.compile("@Path\\(\\s*\"([^\"]*)\"\\s*\\)");
    private static final Pattern VERB = Pattern.compile("@(GET|POST|PUT|DELETE|PATCH|HEAD|OPTIONS)\\b");
    private static final Pattern REQUIRED = Pattern.compile("@RequiredPermissions\\(([^)]*)\\)");
    private static final Pattern PERMISSION_CONSTANT = Pattern.compile("\\b([A-Z][A-Z_]+[A-Z])\\b");
    private static final Pattern LOCATOR_RETURN = Pattern.compile("\\bpublic\\s+(\\w+)\\s+\\w+\\s*\\(");
    private static final Pattern PERMISSION_NAME = Pattern.compile("\\b([A-Z_]+)\\(\"([a-z_]+)\"\\)");
    private static final Pattern VARIABLE = Pattern.compile("\\{\\s*([^}:\\s]+)\\s*(:[^}]*)?}");

    /** One resource method. {@code permissionConstants} are {@code WorkspaceUserPermission} constants. */
    record Endpoint(String template, String method, List<String> permissionConstants) {

        boolean declaresPermissions() {
            return !permissionConstants.isEmpty();
        }
    }

    private OpikBaselineScanner() {
    }

    static List<Endpoint> privateEndpoints() {
        Map<String, String> sources = javaSources();
        List<Endpoint> endpoints = new ArrayList<>();
        sources.values().forEach(source -> {
            Optional<String> base = classPath(source).filter(path -> path.startsWith("/v1/private"));
            base.ifPresent(path -> collect(source, path, sources, endpoints));
        });
        return endpoints;
    }

    /** Permission constant -> permission name, from {@code WorkspaceUserPermission}. */
    static Map<String, String> workspaceUserPermissions() {
        String source = read(OPIK_SOURCES.resolve("infrastructure/auth/WorkspaceUserPermission.java"));
        Matcher matcher = PERMISSION_NAME.matcher(source);
        Map<String, String> names = new java.util.LinkedHashMap<>();
        while (matcher.find()) {
            names.put(matcher.group(1), matcher.group(2));
        }
        return names;
    }

    /** {@code /a/{id}/b/{x: \d+}} becomes {@code /a/{}/b/{}}: variable names and regexes are not part of an address. */
    static String normalize(String template) {
        String normalized = VARIABLE.matcher(template).replaceAll("{}").replaceAll("/+", "/");
        return normalized.length() > 1 && normalized.endsWith("/")
                ? normalized.substring(0, normalized.length() - 1)
                : normalized;
    }

    private static void collect(String source, String prefix, Map<String, String> sources, List<Endpoint> into) {
        for (String member : memberHeads(source)) {
            String path = find(PATH, member).map(sub -> prefix + "/" + sub).orElse(prefix);
            Matcher verb = VERB.matcher(member);
            if (verb.find()) {
                into.add(new Endpoint(normalize(path), verb.group(1), requiredPermissions(member)));
            } else if (find(PATH, member).isPresent()) {
                find(LOCATOR_RETURN, member).map(sources::get)
                        .ifPresent(subResource -> collect(subResource, path, sources, into));
            }
        }
    }

    private static List<String> requiredPermissions(String member) {
        Matcher required = REQUIRED.matcher(member);
        if (!required.find()) {
            return List.of();
        }
        Matcher constant = PERMISSION_CONSTANT.matcher(required.group(1));
        Set<String> constants = new LinkedHashSet<>();
        while (constant.find()) {
            constants.add(constant.group(1));
        }
        return List.copyOf(constants);
    }

    private static Optional<String> classPath(String source) {
        return find(PATH, classHeader(source));
    }

    private static Optional<String> find(Pattern pattern, String text) {
        Matcher matcher = pattern.matcher(text);
        return matcher.find() ? Optional.of(matcher.group(1)) : Optional.empty();
    }

    private static String classHeader(String source) {
        List<String> heads = new ArrayList<>();
        lex(source, heads, true);
        return heads.isEmpty() ? "" : heads.get(0);
    }

    /** The annotations and signature of every member declared directly in the top-level class body. */
    private static List<String> memberHeads(String source) {
        List<String> heads = new ArrayList<>();
        lex(source, heads, false);
        return heads;
    }

    /**
     * A small lexer: skips comments, keeps string, text-block and char literals intact, and splits the class body
     * at brace depth 1 into members, keeping only what precedes each member's body. Braces inside parentheses
     * (annotation arrays) or literals (path templates) do not count.
     */
    private static void lex(String src, List<String> out, boolean headerOnly) {
        StringBuilder buffer = new StringBuilder();
        int braces = 0;
        int parens = 0;
        boolean inBody = false;
        int i = 0;
        while (i < src.length()) {
            char c = src.charAt(i);
            if (src.startsWith("//", i)) {
                int end = src.indexOf('\n', i);
                i = end < 0 ? src.length() : end;
                continue;
            }
            if (src.startsWith("/*", i)) {
                i = src.indexOf("*/", i + 2) + 2;
                continue;
            }
            if (src.startsWith("\"\"\"", i)) {
                int end = src.indexOf("\"\"\"", i + 3) + 3;
                if (!inBody) {
                    buffer.append(src, i, end);
                }
                i = end;
                continue;
            }
            if (c == '"' || c == '\'') {
                int j = i + 1;
                while (src.charAt(j) != c) {
                    j += src.charAt(j) == '\\' ? 2 : 1;
                }
                if (!inBody) {
                    buffer.append(src, i, j + 1);
                }
                i = j + 1;
                continue;
            }
            if (c == '(') {
                parens++;
            } else if (c == ')') {
                parens--;
            } else if (parens == 0 && c == '{') {
                braces++;
                if (braces == 1) {
                    out.add(buffer.toString());
                    if (headerOnly) {
                        return;
                    }
                    out.remove(out.size() - 1);
                    buffer.setLength(0);
                    i++;
                    continue;
                }
                if (braces == 2) {
                    inBody = true;
                }
            } else if (parens == 0 && c == '}') {
                braces--;
                if (braces == 1) {
                    out.add(buffer.toString());
                    buffer.setLength(0);
                    inBody = false;
                    i++;
                    continue;
                }
            } else if (parens == 0 && braces == 1 && c == ';') {
                out.add(buffer.toString());
                buffer.setLength(0);
                i++;
                continue;
            }
            if (!inBody) {
                buffer.append(c);
            }
            i++;
        }
    }

    /** Simple class name -> source, for every Java file under the Opik sources. */
    private static Map<String, String> javaSources() {
        try (Stream<Path> files = Files.walk(OPIK_SOURCES)) {
            return files.filter(file -> file.toString().endsWith(".java"))
                    .collect(Collectors.toMap(file -> file.getFileName().toString().replace(".java", ""),
                            OpikBaselineScanner::read, (first, second) -> first));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String read(Path file) {
        try {
            return Files.readString(file);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

}
