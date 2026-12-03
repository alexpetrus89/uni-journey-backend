package com.alex.unijourneybackend.modules.password_policy.infrastructure.config;

import java.util.Map;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "password")
public class PasswordProperties {

    private int minLength;
    private int maxLength;
    private String specialCharacters;
    private Map<String,String> pattern;
    private Blacklist blacklist = new Blacklist();

    public int getMinLength() { return minLength; }
    public int getMaxLength() { return maxLength; }
    public String getSpecialCharacters() { return specialCharacters; }
    public Map<String,String> getPattern() { return pattern; }
    public Blacklist getBlacklist() { return blacklist; }

    public void setMinLength(int minLength) { this.minLength = minLength; }
    public void setMaxLength(int maxLength) { this.maxLength = maxLength; }
    public void setSpecialCharacters(String specialCharacters) { this.specialCharacters = specialCharacters; }
    public void setPattern(Map<String,String> pattern) { this.pattern = pattern; }
    public void setBlacklist(Blacklist blacklist) { this.blacklist = blacklist; }

    public static class Blacklist {

        private boolean enabled;
        private String file;
        private long expectedSize;
        private double falsePositiveRate;

        public boolean isEnabled() { return enabled; }
        public String getFile() { return file; }
        public long getExpectedSize() { return expectedSize; }
        public double getFalsePositiveRate() { return falsePositiveRate; }

        public void setEnabled(String enabled) {
            if (enabled != null)
                this.enabled = Boolean.parseBoolean(enabled);
        }
        public void setFile(String file) { this.file = file; }
        public void setExpectedSize(long expectedSize) { this.expectedSize = expectedSize; }
        public void setFalsePositiveRate(double falsePositiveRate) { this.falsePositiveRate = falsePositiveRate; }

    }


}
