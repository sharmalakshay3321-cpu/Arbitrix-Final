import java.util.Locale;

public class Trade {
    private final int id;
    private final String buyExchange;
    private final String sellExchange;
    private final double quantity;
    private final double buyPrice;
    private final double sellPrice;
    private final double fees;
    private final double profit;
    private final String time;

    public Trade(int id, String buyExchange, String sellExchange, double quantity,
                 double buyPrice, double sellPrice, double fees, double profit, String time) {
        this.id = id;
        this.buyExchange = buyExchange;
        this.sellExchange = sellExchange;
        this.quantity = quantity;
        this.buyPrice = buyPrice;
        this.sellPrice = sellPrice;
        this.fees = fees;
        this.profit = profit;
        this.time = time;
    }

    public int getId() {
        return id;
    }
    public String getBuyExchange() {
        return buyExchange;
    }
    public String getSellExchange() {
        return sellExchange;
    }
    public double getQuantity() {
        return quantity;
    }
    public double getBuyPrice() {
        return buyPrice;
    }
    public double getSellPrice() {
        return sellPrice;
    }
    public double getFees() {
        return fees;
    }
    public double getProfit() {
        return profit;
    }
    public String getTime() {
        return time;
    }

    @Override
    public String toString() {
        return String.format(Locale.US, "%4d  %-8s -> %-8s  %10.8f BTC  Profit: %10.6f USDT  %s",
                id, buyExchange, sellExchange, quantity, profit, time);
    }
}
