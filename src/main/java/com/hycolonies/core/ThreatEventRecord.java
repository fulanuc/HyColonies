package com.hycolonies.core;

import java.util.Objects;

/**
 * Historical log entry for a dynamic regional threat or raid.
 */
public class ThreatEventRecord {

    private long day;
    private String targetColonyId;
    private ThreatType threatType;
    private double severity;
    private double defensePower;
    private double alliedReinforcements;
    private boolean repelled;
    private double treasuryLoss;
    private double stockLoss;
    private int populationLoss;
    private String summary;

    public ThreatEventRecord() {
    }

    public ThreatEventRecord(
            long day,
            String targetColonyId,
            ThreatType threatType,
            double severity,
            double defensePower,
            double alliedReinforcements,
            boolean repelled,
            double treasuryLoss,
            double stockLoss,
            int populationLoss,
            String summary
    ) {
        this.day = day;
        this.targetColonyId = targetColonyId;
        this.threatType = threatType;
        this.severity = Math.round(severity * 100.0) / 100.0;
        this.defensePower = Math.round(defensePower * 100.0) / 100.0;
        this.alliedReinforcements = Math.round(alliedReinforcements * 100.0) / 100.0;
        this.repelled = repelled;
        this.treasuryLoss = Math.round(treasuryLoss * 100.0) / 100.0;
        this.stockLoss = Math.round(stockLoss * 100.0) / 100.0;
        this.populationLoss = populationLoss;
        this.summary = summary;
    }

    public long getDay() {
        return day;
    }

    public String getTargetColonyId() {
        return targetColonyId;
    }

    public ThreatType getThreatType() {
        return threatType;
    }

    public double getSeverity() {
        return severity;
    }

    public double getDefensePower() {
        return defensePower;
    }

    public double getAlliedReinforcements() {
        return alliedReinforcements;
    }

    public boolean isRepelled() {
        return repelled;
    }

    public double getTreasuryLoss() {
        return treasuryLoss;
    }

    public double getStockLoss() {
        return stockLoss;
    }

    public int getPopulationLoss() {
        return populationLoss;
    }

    public String getSummary() {
        return summary;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ThreatEventRecord that)) return false;
        return day == that.day
                && Double.compare(that.severity, severity) == 0
                && Double.compare(that.defensePower, defensePower) == 0
                && Double.compare(that.alliedReinforcements, alliedReinforcements) == 0
                && repelled == that.repelled
                && Double.compare(that.treasuryLoss, treasuryLoss) == 0
                && Double.compare(that.stockLoss, stockLoss) == 0
                && populationLoss == that.populationLoss
                && Objects.equals(targetColonyId, that.targetColonyId)
                && threatType == that.threatType
                && Objects.equals(summary, that.summary);
    }

    @Override
    public int hashCode() {
        return Objects.hash(day, targetColonyId, threatType, severity, defensePower,
                alliedReinforcements, repelled, treasuryLoss, stockLoss, populationLoss, summary);
    }
}
