package com.resumeanalyzer.analysis;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;

@Service
public class AtsScoringService {

    private static final List<String> SKILL_DICTIONARY = List.of(
            "Java", "Spring Boot", "Spring Framework", "Spring Data JPA", "Hibernate",
            "Python", "JavaScript", "TypeScript", "React", "Angular", "Vue.js", "Node.js",
            "HTML", "CSS", "Tailwind CSS", "SQL", "PostgreSQL", "MySQL", "MongoDB", "Redis",
            "Docker", "Kubernetes", "AWS", "Azure", "GCP", "Git", "Maven", "Gradle",
            "REST API", "GraphQL", "Microservices", "Kafka", "RabbitMQ", "CI/CD",
            "JUnit", "Mockito", "Linux", "Agile", "Scrum", "System Design", "C++", "Go"
    );

    private static final Set<String> STOPWORDS = Set.of(
            "and", "the", "for", "with", "that", "this", "from", "will", "have", "are",
            "you", "your", "our", "can", "all", "not", "but", "who", "what", "when",
            "where", "which", "work", "working", "team", "role", "job", "description",
            "requirements", "required", "preferred", "experience", "years", "year",
            "strong", "good", "skills", "knowledge", "ability", "using", "into",
            "about", "more", "than", "also", "such", "other", "must", "should"
    );

    private static final Pattern EMAIL_PATTERN = Pattern.compile("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}");
    private static final Pattern PHONE_PATTERN = Pattern.compile("(\\+?\\d[\\d\\s().-]{7,}\\d)");
    private static final Pattern METRIC_PATTERN = Pattern.compile("\\b\\d+(\\.\\d+)?(%|x|\\+|k|m|ms|s)?\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern ACTION_VERB_PATTERN = Pattern.compile(
            "\\b(built|designed|developed|implemented|engineered|optimized|reduced|improved|increased|architected|led|automated|deployed|migrated|created|delivered)\\b",
            Pattern.CASE_INSENSITIVE
    );

    public AtsEvaluation evaluate(String resumeText, String jobTitle, String jobDescription) {
        String safeResume = resumeText != null ? resumeText : "";
        String lowerResume = safeResume.toLowerCase(Locale.ROOT);
        boolean hasJobDescription = jobDescription != null && !jobDescription.isBlank();
        String combinedJobText = ((jobTitle != null ? jobTitle + " " : "") + (jobDescription != null ? jobDescription : "")).trim();

        List<String> resumeSkills = detectSkills(safeResume);
        List<String> matchedSkills;
        List<String> missingSkills;
        List<String> missingKeywords;

        int skillsScore;
        String skillsExplanation;
        int jobReqScore;
        String jobReqExplanation;

        if (hasJobDescription) {
            List<String> jdSkills = detectSkills(combinedJobText);
            if (jdSkills.isEmpty()) {
                matchedSkills = resumeSkills;
                missingSkills = List.of();
                skillsScore = Math.min(30, Math.max(resumeSkills.isEmpty() ? 6 : 12, resumeSkills.size() * 4));
                skillsExplanation = "No standard technical skills detected in job description; scored based on "
                        + resumeSkills.size() + " verified skills in resume.";
            } else {
                matchedSkills = jdSkills.stream().filter(s -> containsSkill(safeResume, s)).toList();
                missingSkills = jdSkills.stream().filter(s -> !containsSkill(safeResume, s)).toList();
                double ratio = (double) matchedSkills.size() / jdSkills.size();
                skillsScore = (int) Math.round(ratio * 30.0);
                skillsExplanation = String.format("Matched %d of %d skills mentioned in the job description.",
                        matchedSkills.size(), jdSkills.size());
            }

            List<String> jdKeywords = extractKeywords(combinedJobText);
            if (jdKeywords.isEmpty()) {
                missingKeywords = List.of();
                jobReqScore = 15;
                jobReqExplanation = "Job description contained minimal keyword tokens; baseline requirement score assigned.";
            } else {
                List<String> matchedKw = new ArrayList<>();
                List<String> missingKw = new ArrayList<>();
                for (String kw : jdKeywords) {
                    if (containsToken(lowerResume, kw)) {
                        matchedKw.add(kw);
                    } else {
                        missingKw.add(kw);
                    }
                }
                missingKeywords = missingKw.stream().limit(12).toList();
                double kwRatio = (double) matchedKw.size() / jdKeywords.size();
                jobReqScore = (int) Math.round(kwRatio * 25.0);
                jobReqExplanation = String.format("Matched %d of %d key terms from the target job requirements.",
                        matchedKw.size(), jdKeywords.size());
            }
        } else {
            matchedSkills = resumeSkills;
            missingSkills = List.of();
            missingKeywords = List.of();

            skillsScore = Math.min(30, resumeSkills.size() * 3 + (resumeSkills.size() >= 4 ? 3 : 0));
            skillsExplanation = String.format(
                    "Detected %d verified technical skills in the resume (general evaluation without job description).",
                    resumeSkills.size());

            int readiness = 0;
            if (containsAny(lowerResume, "summary", "objective", "profile", "developer", "engineer", "analyst")) {
                readiness += 9;
            }
            if (resumeSkills.size() >= 5) {
                readiness += 10;
            } else if (!resumeSkills.isEmpty()) {
                readiness += 5;
            }
            if (containsAny(lowerResume, "responsibilities", "experience", "projects", "internship")) {
                readiness += 6;
            }
            jobReqScore = Math.min(25, readiness);
            jobReqExplanation = "General role readiness evaluated across role clarity and technical focus (no job description provided).";
        }

        CategoryScore projectsCategory = scoreProjects(safeResume, lowerResume);
        CategoryScore expEduCategory = scoreExperienceAndEducation(lowerResume);
        CategoryScore formattingCategory = scoreFormatting(safeResume, lowerResume);
        CategoryScore contentCategory = scoreContentQuality(safeResume);

        List<CategoryScore> breakdown = List.of(
                new CategoryScore("skillsMatching", "Skills Matching", skillsScore, 30, 30, skillsExplanation),
                new CategoryScore("jobRequirementMatching", "Job Requirement Matching", jobReqScore, 25, 25, jobReqExplanation),
                projectsCategory,
                expEduCategory,
                formattingCategory,
                contentCategory
        );

        int totalAts = breakdown.stream().mapToInt(CategoryScore::score).sum();
        totalAts = Math.max(0, Math.min(100, totalAts));

        int matchScore = (int) Math.round(((skillsScore + jobReqScore) / 55.0) * 100.0);
        matchScore = Math.max(0, Math.min(100, matchScore));

        return new AtsEvaluation(
                totalAts,
                matchScore,
                breakdown,
                matchedSkills,
                missingSkills,
                missingKeywords
        );
    }

    private CategoryScore scoreProjects(String resumeText, String lowerResume) {
        int score = 0;
        List<String> notes = new ArrayList<>();

        if (containsAny(lowerResume, "projects", "key projects", "academic projects", "personal projects")) {
            score += 6;
            notes.add("dedicated Projects section present");
        }
        if (containsAny(lowerResume, "github.com", "gitlab.com", "demo", "deployed", "live")) {
            score += 3;
            notes.add("project links or deployment references found");
        }
        int techHits = detectSkills(resumeText).size();
        if (techHits >= 3) {
            score += 3;
            notes.add("concrete technologies referenced");
        } else if (techHits >= 1) {
            score += 1;
        }
        if (ACTION_VERB_PATTERN.matcher(resumeText).results().count() >= 3) {
            score += 3;
            notes.add("action-oriented implementation details");
        }

        score = Math.min(15, score);
        String explanation = notes.isEmpty()
                ? "No explicit Projects section or implementation links detected."
                : "Project score based on: " + String.join(", ", notes) + ".";
        return new CategoryScore("projectQuality", "Project Quality", score, 15, 15, explanation);
    }

    private CategoryScore scoreExperienceAndEducation(String lowerResume) {
        int score = 0;
        boolean hasExp = containsAny(lowerResume, "experience", "employment", "work history", "internship", "intern");
        boolean hasEdu = containsAny(lowerResume, "education", "bachelor", "master", "b.tech", "b.e", "b.sc", "m.tech", "degree", "university", "college", "cgpa", "gpa");
        boolean hasDates = Pattern.compile("\\b(19|20)\\d{2}\\b").matcher(lowerResume).find();

        if (hasExp) score += 4;
        if (hasEdu) score += 4;
        if (hasDates) score += 2;

        String explanation = String.format("Experience section: %s; Education section: %s; Timeline dates: %s.",
                hasExp ? "found" : "missing",
                hasEdu ? "found" : "missing",
                hasDates ? "found" : "missing");
        return new CategoryScore("experienceAndEducation", "Experience & Education", Math.min(10, score), 10, 10, explanation);
    }

    private CategoryScore scoreFormatting(String resumeText, String lowerResume) {
        int score = 0;
        boolean hasEmail = EMAIL_PATTERN.matcher(resumeText).find();
        boolean hasPhoneOrLink = PHONE_PATTERN.matcher(resumeText).find() || containsAny(lowerResume, "linkedin.com", "github.com");
        int wordCount = resumeText.isBlank() ? 0 : resumeText.trim().split("\\s+").length;

        int sectionHeaders = 0;
        for (String header : List.of("summary", "skills", "experience", "projects", "education")) {
            if (lowerResume.contains(header)) {
                sectionHeaders++;
            }
        }

        if (hasEmail) score += 3;
        if (hasPhoneOrLink) score += 2;
        if (sectionHeaders >= 3) {
            score += 3;
        } else if (sectionHeaders >= 1) {
            score += 1;
        }
        if (wordCount >= 150 && wordCount <= 1500) {
            score += 2;
        } else if (wordCount >= 60) {
            score += 1;
        }

        String explanation = String.format("Contact email: %s, phone/profile: %s, standard sections: %d/5, word count: %d.",
                hasEmail ? "yes" : "no",
                hasPhoneOrLink ? "yes" : "no",
                sectionHeaders,
                wordCount);
        return new CategoryScore("atsFormatting", "ATS Formatting", Math.min(10, score), 10, 10, explanation);
    }

    private CategoryScore scoreContentQuality(String resumeText) {
        long metricCount = METRIC_PATTERN.matcher(resumeText).results().count();
        long actionVerbCount = ACTION_VERB_PATTERN.matcher(resumeText).results().count();
        int bulletLines = 0;
        for (String line : resumeText.split("\n")) {
            String trimmed = line.trim();
            if (trimmed.startsWith("-") || trimmed.startsWith("*") || trimmed.startsWith("•")) {
                bulletLines++;
            }
        }

        int score = 0;
        if (actionVerbCount >= 5) score += 4;
        else if (actionVerbCount >= 2) score += 2;

        if (metricCount >= 4) score += 4;
        else if (metricCount >= 1) score += 2;

        if (bulletLines >= 3 || resumeText.length() >= 500) score += 2;

        String explanation = String.format("Detected %d action verbs and %d quantitative/numeric markers.",
                actionVerbCount, metricCount);
        return new CategoryScore("contentQuality", "Content Quality", Math.min(10, score), 10, 10, explanation);
    }

    private List<String> detectSkills(String text) {
        List<String> found = new ArrayList<>();
        for (String skill : SKILL_DICTIONARY) {
            if (containsSkill(text, skill)) {
                found.add(skill);
            }
        }
        return found;
    }

    private boolean containsSkill(String text, String skill) {
        String escaped = Pattern.quote(skill.toLowerCase(Locale.ROOT));
        String pattern = "(?<![a-z0-9])" + escaped + "(?![a-z0-9])";
        return Pattern.compile(pattern, Pattern.CASE_INSENSITIVE).matcher(text).find();
    }

    private boolean containsToken(String lowerText, String token) {
        String pattern = "(?<![a-z0-9])" + Pattern.quote(token) + "(?![a-z0-9])";
        return Pattern.compile(pattern).matcher(lowerText).find();
    }

    private boolean containsAny(String lowerText, String... terms) {
        for (String term : terms) {
            if (lowerText.contains(term)) {
                return true;
            }
        }
        return false;
    }

    private List<String> extractKeywords(String text) {
        Set<String> keywords = new LinkedHashSet<>();
        Matcher matcher = Pattern.compile("[a-zA-Z][a-zA-Z0-9+#.-]{2,}").matcher(text.toLowerCase(Locale.ROOT));
        while (matcher.find() && keywords.size() < 25) {
            String word = matcher.group().replaceAll("[.,;:]+$", "");
            if (word.length() >= 3 && !STOPWORDS.contains(word)) {
                keywords.add(word);
            }
        }
        return new ArrayList<>(keywords);
    }

    public record CategoryScore(
            String key,
            String label,
            int score,
            int maxScore,
            int weightPercent,
            String explanation
    ) {}

    public record AtsEvaluation(
            int atsScore,
            int matchScore,
            List<CategoryScore> breakdown,
            List<String> matchedSkills,
            List<String> missingSkills,
            List<String> missingKeywords
    ) {}
}
