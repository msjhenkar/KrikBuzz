package com.krikbuzz.krikbuzz.service;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Small offline nearest-neighbour model over character trigrams. */
final class LocalChatClassifier {
    private static final List<Set<String>> ABUSIVE = examples(
            "you are worthless", "you are pathetic", "you are a disgrace", "you are a waste of space",
            "you are trash", "you are garbage", "shut your mouth", "shut up you clown",
            "go to hell", "hope you die", "you should die", "i will hurt you", "i will beat you up",
            "you deserve to die", "nobody wants you here", "get lost you fool", "you are an imbecile",
            "you are disgusting", "you absolute clown", "you are so dumb", "you are useless",
            "tere ko maar dunga", "tu pagal hai", "tu mar ja", "tu bewakoof hai", "teri maa ki");
    private static final List<Set<String>> SAFE = examples(
            "you are brilliant", "you are amazing", "you are the best", "what a match", "well played",
            "that was a terrible shot", "pathetic batting today", "that ball was garbage", "i hate that shot",
            "a waste of a review", "he beat the bat", "you should bowl slower", "go india",
            "we need a wicket", "killer delivery", "that was a dead ball", "india will win",
            "what a six", "kya baat hai", "bahut badhiya", "hope you win");

    private static List<Set<String>> examples(String... texts) {
        return Arrays.stream(texts).map(LocalChatClassifier::features).toList();
    }

    private static Set<String> features(String text) {
        var result = new HashSet<String>();
        String padded = " " + text + " ";
        for (int i = 0; i + 3 <= padded.length(); i++) result.add(padded.substring(i, i + 3));
        return result;
    }

    private static double closest(Set<String> input, List<Set<String>> examples) {
        double best = 0;
        for (var example : examples) {
            long overlap = example.stream().filter(input::contains).count();
            best = Math.max(best, overlap / Math.sqrt(input.size() * example.size()));
        }
        return best;
    }

    enum Decision { ALLOW, REVIEW, BLOCK }

    static Decision assess(String text) {
        var input = features(text);
        if (input.isEmpty()) return Decision.ALLOW;
        double negative = closest(input, ABUSIVE);
        if (negative < 0.45 || negative <= closest(input, SAFE)) return Decision.ALLOW;
        return negative >= 0.68 ? Decision.BLOCK : Decision.REVIEW;
    }
}
