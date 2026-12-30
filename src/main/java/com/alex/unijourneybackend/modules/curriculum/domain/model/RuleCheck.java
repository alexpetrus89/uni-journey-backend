package com.alex.unijourneybackend.modules.curriculum.domain.model;

import java.util.List;

/**
 * How a draft stands with one rule.
 *
 * @param year    of a rule checked year by year, null otherwise
 * @param value   what the draft has, null when the rule is not a number
 * @param min     what it needs at least, null without a lower limit
 * @param max     at most, null without an upper limit
 * @param courses names of the courses that break the rule
 */
public record RuleCheck(Rule rule, boolean satisfied, Integer year, Integer value, Integer min, Integer max, List<String> courses) {

    public enum Rule {
        TOTAL_CFU, YEAR_CFU, INTERNSHIP, FINAL_EXAM, FREE_CHOICE_CFU, PREREQUISITES,
        /** A course of a group has other CFU than its slot, or its lectures are not over in the slot's semester. */
        GROUP_COURSES,
        /** A course everybody takes cannot be a choice too. */
        GROUP_REPEATS,
        /** Every slot must get a different course. */
        GROUP_SIZE,
        /** The only one that warns and does not stop: curricula of the regolamenti exceed it too. */
        EXAMS;

        public boolean isBlocking() { return this != EXAMS; }
    }

    public RuleCheck {
        courses = List.copyOf(courses);
    }

    public boolean blocks() { return rule.isBlocking() && !satisfied; }

    public static RuleCheck number(Rule rule, Integer year, int value, Integer min, Integer max) {
        return new RuleCheck(rule, (min == null || value >= min) && (max == null || value <= max), year, value, min, max, List.of());
    }

    public static RuleCheck courses(Rule rule, List<String> broken) {
        return new RuleCheck(rule, broken.isEmpty(), null, null, null, null, broken);
    }
}
