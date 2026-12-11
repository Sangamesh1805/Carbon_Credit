package com.carboncredit.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * Configuration properties for the Monthly Emission Settlement Engine.
 *
 * Supports:
 * - Settlement mode: NORMAL (calendar month) or DEMO (configurable short duration)
 * - Demo duration in minutes (default: 5)
 * - No-data policy: REJECT (controlled failure) or ZERO (zero emissions)
 * - Scheduler configuration (enabled flag and cron expression)
 */
@Configuration
@ConfigurationProperties(prefix = "app.settlement")
public class SettlementProperties {

    public enum Mode {
        NORMAL,
        DEMO
    }

    public enum NoDataPolicy {
        REJECT,
        ZERO
    }

    private Mode mode = Mode.NORMAL;
    private int demoDurationMinutes = 5;
    private NoDataPolicy noDataPolicy = NoDataPolicy.REJECT;
    private Scheduler scheduler = new Scheduler();

    public static class Scheduler {
        private boolean enabled = true;
        private String cron = "0 5 0 1 * ?";

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public String getCron() {
            return cron;
        }

        public void setCron(String cron) {
            this.cron = cron;
        }
    }

    public Mode getMode() {
        return mode;
    }

    public void setMode(Mode mode) {
        this.mode = mode;
    }

    public int getDemoDurationMinutes() {
        return demoDurationMinutes;
    }

    public void setDemoDurationMinutes(int demoDurationMinutes) {
        this.demoDurationMinutes = demoDurationMinutes;
    }

    public NoDataPolicy getNoDataPolicy() {
        return noDataPolicy;
    }

    public void setNoDataPolicy(NoDataPolicy noDataPolicy) {
        this.noDataPolicy = noDataPolicy;
    }

    public Scheduler getScheduler() {
        return scheduler;
    }

    public void setScheduler(Scheduler scheduler) {
        this.scheduler = scheduler;
    }
}
