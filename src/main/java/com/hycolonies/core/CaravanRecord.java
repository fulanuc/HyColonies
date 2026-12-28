package com.hycolonies.core;

import java.util.Objects;

/**
 * Represents a multi-day inter-colony trade caravan.
 */
public class CaravanRecord {

    public enum Status {
        IN_TRANSIT,
        DELIVERED,
        AMBUSHED
    }

    private String id;
    private String originColonyId;
    private String destinationColonyId;
    private Commodity commodity;
    private double quantity;
    private double unitPrice;
    private long departedDay;
    private long arrivalDay;
    private double escortRating;
    private Status status;
    private double profitHyCoins;

    public CaravanRecord() {
    }

    public CaravanRecord(
            String id,
            String originColonyId,
            String destinationColonyId,
            Commodity commodity,
            double quantity,
            double unitPrice,
            long departedDay,
            long arrivalDay,
            double escortRating
    ) {
        this.id = id;
        this.originColonyId = originColonyId;
        this.destinationColonyId = destinationColonyId;
        this.commodity = commodity;
        this.quantity = Math.round(quantity * 100.0) / 100.0;
        this.unitPrice = Math.round(unitPrice * 100.0) / 100.0;
        this.departedDay = departedDay;
        this.arrivalDay = arrivalDay;
        this.escortRating = Math.round(escortRating * 100.0) / 100.0;
        this.status = Status.IN_TRANSIT;
        this.profitHyCoins = 0.0;
    }

    public String getId() {
        return id;
    }

    public String getOriginColonyId() {
        return originColonyId;
    }

    public String getDestinationColonyId() {
        return destinationColonyId;
    }

    public Commodity getCommodity() {
        return commodity;
    }

    public double getQuantity() {
        return quantity;
    }

    public double getUnitPrice() {
        return unitPrice;
    }

    public long getDepartedDay() {
        return departedDay;
    }

    public long getArrivalDay() {
        return arrivalDay;
    }

    public double getEscortRating() {
        return escortRating;
    }

    public Status getStatus() {
        return status;
    }

    public void setStatus(Status status) {
        this.status = status;
    }

    public double getProfitHyCoins() {
        return profitHyCoins;
    }

    public void setProfitHyCoins(double profitHyCoins) {
        this.profitHyCoins = Math.round(profitHyCoins * 100.0) / 100.0;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof CaravanRecord that)) return false;
        return Double.compare(that.quantity, quantity) == 0
                && Double.compare(that.unitPrice, unitPrice) == 0
                && departedDay == that.departedDay
                && arrivalDay == that.arrivalDay
                && Double.compare(that.escortRating, escortRating) == 0
                && Double.compare(that.profitHyCoins, profitHyCoins) == 0
                && Objects.equals(id, that.id)
                && Objects.equals(originColonyId, that.originColonyId)
                && Objects.equals(destinationColonyId, that.destinationColonyId)
                && commodity == that.commodity
                && status == that.status;
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, originColonyId, destinationColonyId, commodity, quantity, unitPrice,
                departedDay, arrivalDay, escortRating, status, profitHyCoins);
    }
}
