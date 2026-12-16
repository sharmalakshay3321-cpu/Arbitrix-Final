public class Exchange {
    private final String name;
    private double price;
    private double usdtBalance;
    private double btcBalance;

    public Exchange(String name, double price, double usdtBalance, double btcBalance) {
        this.name = name;
        this.price = price;
        this.usdtBalance = usdtBalance;
        this.btcBalance = btcBalance;
    }

    public String getName() {
        return name;
    }
    public double getPrice() {
        return price;
    }
    public double getUsdtBalance() {
        return usdtBalance;
    }
    public double getBtcBalance() {
        return btcBalance;
    }
    public void setPrice(double price) {
        this.price = price;
    }
    public void setUsdtBalance(double balance) {
        usdtBalance = balance;
    }
    public void setBtcBalance(double balance) {
        btcBalance = balance;
    }
}
