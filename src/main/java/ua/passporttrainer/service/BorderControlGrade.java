package ua.passporttrainer.service;

/** Qualitative grade of a completed border-control run. */
public enum BorderControlGrade {
    EXCELLENT,
    GOOD,
    NEEDS_WORK;

    /** At least 90% is excellent, at least 70% is good, anything lower needs more training. */
    public static BorderControlGrade of(int correct, int total) {
        if (total <= 0 || correct < 0 || correct > total) {
            throw new IllegalArgumentException("Invalid score");
        }
        int percent = Math.round(correct * 100.0f / total);
        if (percent >= 90) {
            return EXCELLENT;
        }
        return percent >= 70 ? GOOD : NEEDS_WORK;
    }
}
