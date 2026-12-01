package rescue;

import java.util.List;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

// Concurrency + realization: IncidentProcessor implements Runnable.
// Several worker threads take incoming reports from one shared queue. Each worker creates the incident,
// calculates its priority and searches for suitable teams - at the same time as the other workers.
// The IncidentManager, FileManager and RescueTeam methods they call are synchronized or thread-safe.
public final class IncidentProcessor implements Runnable {
    private final BlockingQueue<Map<String, String>> reportQueue = new LinkedBlockingQueue<>();
    private final ExecutorService executor;
    private final IncidentManager manager;
    private volatile boolean accepting = true;

    public IncidentProcessor(IncidentManager manager, int workers) {
        this.manager = manager;
        this.executor = Executors.newFixedThreadPool(workers);
        for (int i = 0; i < workers; i++) {
            executor.submit(this);               // every worker thread runs this same run() method
        }
    }

    // Puts a report on the queue; a worker thread will process it
    public void submitReport(Map<String, String> details) {
        if (!accepting) {
            throw new IllegalStateException("The processor has been shut down.");
        }
        reportQueue.offer(details);
    }

    @Override
    public void run() {
        String thread = Thread.currentThread().getName();
        try {
            while (accepting || !reportQueue.isEmpty()) {
                Map<String, String> details = reportQueue.poll(200, TimeUnit.MILLISECONDS);
                if (details == null) {
                    continue;
                }
                try {
                    RescueIncident incident = manager.reportIncident(details);
                    List<RescueTeam> teams = manager.searchAvailableTeams(incident);
                    System.out.printf("[%s] %s -> %s priority (score %d), %s%n", thread,
                            incident.getIncidentId(), incident.getPriorityLevel(), incident.getPriorityScore(),
                            teams.isEmpty() ? "no suitable team, so PENDING_ASSIGNMENT"
                                    : teams.size() + " suitable team(s), best: " + teams.get(0).getTeamId());
                } catch (RescueException e) {
                    System.out.printf("[%s] Report rejected [%s]: %s%n", thread, e.getErrorType(), e.getMessage());
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    // Stops accepting reports, lets the workers finish the queue, then waits for them
    public void shutdown() {
        accepting = false;
        executor.shutdown();
        try {
            if (!executor.awaitTermination(15, TimeUnit.SECONDS)) {
                executor.shutdownNow();
            }
        } catch (InterruptedException e) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}
