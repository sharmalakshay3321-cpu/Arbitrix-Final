import java.util.Random;

public class MarketFeed implements Runnable {
    public static final int UPDATE_INTERVAL_SECONDS = 15;

    private final Market market;
    private final String exchangeName;
    private final Random random = new Random();

    public MarketFeed(Market market, String exchangeName) {
        this.market = market;
        this.exchangeName = exchangeName;
    }

    @Override
    public void run() {
        try {
            while (!Thread.currentThread().isInterrupted()) {
                Thread.sleep(UPDATE_INTERVAL_SECONDS * 1000L);
                market.updatePrice(exchangeName, generatePrice());
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    public double generatePrice() {
        return 66700 + random.nextInt(601);
    }
}
