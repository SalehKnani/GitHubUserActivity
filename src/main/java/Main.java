import java.net.http.*;
import java.net.URI;
import java.io.*;
import java.util.*;
import com.google.gson.*;

public class Main {
    public static void main(String[] args) throws Exception {
        String username = (args.length > 0) ? args[0] : "SalehKnani";
        System.out.println(username);
        Map<String, Map<String, Integer>> grouped = fetchAndGroup(username);
        printSummary(grouped);
    }

    static Map<String, Map<String, Integer>> fetchAndGroup(String username) throws IOException, InterruptedException {
        String url = "https://api.github.com/users/" + username + "/events";
        HttpClient client = HttpClient.newHttpClient();
        HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                .header("Accept", "application/vnd.github.v3+json")
                .header("User-Agent", "JavaApp")
                .build();

        HttpResponse<String> res = client.send(req, HttpResponse.BodyHandlers.ofString());
        if (res.statusCode() != 200) throw new RuntimeException("GitHub API error: " + res.statusCode());

        JsonArray events = JsonParser.parseString(res.body()).getAsJsonArray();

        // repo -> (label -> count)
        Map<String, Map<String, Integer>> grouped = new TreeMap<>();
        for (JsonElement el : events) {
            JsonObject ev = el.getAsJsonObject();
            String type = ev.get("type").getAsString();
            String repoFull = ev.getAsJsonObject("repo").get("name").getAsString(); // owner/name
            String repo = prettifyRepo(repoFull); // "software project", "e-commerce", etc.

            String label = labelFor(type);
            if (label == null) continue; // skip rare types you don't care about

            grouped.computeIfAbsent(repo, r -> new TreeMap<>());
            Map<String, Integer> byType = grouped.get(repo);
            byType.put(label, byType.getOrDefault(label, 0) + 1);
        }
        return grouped;
    }

    static void printSummary(Map<String, Map<String, Integer>> grouped) {
        for (var repoEntry : grouped.entrySet()) {
            String repo = repoEntry.getKey();
            System.out.println(repo);
            Map<String, Integer> byType = repoEntry.getValue();

            for (var typeEntry : byType.entrySet()) {
                String label = typeEntry.getKey();
                int count = typeEntry.getValue();

                // Format: verbs -> "created" / "3 pushed"
                // nouns -> "issue" / "2 pull requests"
                if (isNounLabel(label)) {
                    String text = (count == 1) ? label : pluralize(label);
                    System.out.println("- " + (count == 1 ? "" : (count + " ")) + text);
                } else {
                    // verb label (past participle)
                    System.out.println("- " + (count == 1 ? "" : (count + " ")) + label);
                }
            }
            System.out.println();
        }
    }

    // Map GitHub event types to simple labels you wanted
    static String labelFor(String type) {
        return switch (type) {
            case "CreateEvent" -> "created";                 // verb
            case "DeleteEvent" -> "deleted";                 // verb
            case "PushEvent" -> "pushed";                    // verb
            case "ForkEvent" -> "forked";                    // verb
            case "WatchEvent" -> "starred";                  // verb
            case "PublicEvent" -> "publicized";              // verb

            case "PullRequestEvent" -> "pull request";       // noun
            case "IssuesEvent" -> "issue";                   // noun
            case "IssueCommentEvent" -> "issue comment";     // noun
            case "CommitCommentEvent" -> "commit comment";   // noun
            case "PullRequestReviewEvent" -> "review";       // noun
            case "PullRequestReviewCommentEvent" -> "review comment"; // noun
            case "ReleaseEvent" -> "release";                // noun
            case "GollumEvent" -> "wiki update";             // noun
            case "DiscussionEvent" -> "discussion";          // noun
            case "MemberEvent" -> "member change";           // noun
            default -> null; // ignore other/rare types
        };
    }

    static boolean isNounLabel(String label) {
        return Set.of(
                "pull request", "issue", "issue comment", "commit comment",
                "review", "review comment", "release", "wiki update",
                "discussion", "member change"
        ).contains(label);
    }

    static String pluralize(String noun) {
        // quick, good-enough pluralization for our labels
        if (noun.endsWith("y")) return noun.substring(0, noun.length() - 1) + "ies";
        if (noun.endsWith("s")) return noun + "es";
        return noun + "s";
    }

    static String prettifyRepo(String full) {
        // "Owner/repo-name" -> "repo name"
        int slash = full.indexOf('/');
        String repo = (slash >= 0) ? full.substring(slash + 1) : full;
        return repo.replace('-', ' ');
    }
}
