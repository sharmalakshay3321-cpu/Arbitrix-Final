import java.util.ArrayList;
import java.util.HashMap;

public class Market {
    private final HashMap<String, Exchange> exchanges = new HashMap<>();
    private final ArrayList<Thread> threads = new ArrayList<>();
    private boolean running;

    public Market() {
        for (String name : new String[]{"AlphaEx", "BetaEx", "GammaEx"}) {
            exchanges.put(name, new Exchange(name, 67000, 0, 0));
        }
    }

    // Only the main thread starts and stops the market.
    public void startMarket() {
        if (running) {
            return;
        }
        for (String name : exchanges.keySet()) {
            MarketFeed feed = new MarketFeed(this, name);
            updatePrice(name, feed.generatePrice());
            Thread thread = new Thread(feed, name);
            threads.add(thread);
            thread.start();
        }
        running = true;
    }

    public void stopMarket() {
        for (Thread thread : threads) {
            thread.interrupt();
        }
        // Do not hold the market lock while joining workers.
        boolean interrupted = false;
        for (Thread thread : threads) {
            while (thread.isAlive()) {
                try {
                    thread.join();
                } catch (InterruptedException e) {
                    interrupted = true;
                }
            }
        }
        threads.clear();
        running = false;
        if (interrupted) {
            Thread.currentThread().interrupt();
        }
    }

    public boolean isRunning() {
        return running;
    }

    public synchronized void updatePrice(String name, double price) {
        exchanges.get(name).setPrice(price);
    }

    public synchronized void updateBalance(Exchange balance) {
        Exchange exchange = exchanges.get(balance.getName());
        exchange.setUsdtBalance(balance.getUsdtBalance());
        exchange.setBtcBalance(balance.getBtcBalance());
    }

    // Copy objects as well as the collection to protect the price snapshot.
    public synchronized ArrayList<Exchange> getExchanges() {
        ArrayList<Exchange> copy = new ArrayList<>();
        for (Exchange e : exchanges.values()) {
            copy.add(new Exchange(e.getName(), e.getPrice(), e.getUsdtBalance(), e.getBtcBalance()));
        }
        copy.sort((a, b) -> a.getName().compareTo(b.getName()));
        return copy;
    }
}
