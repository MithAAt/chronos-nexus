package chronosnexus;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import chronosnexus.MissionScheduler.Job;
import chronosnexus.MissionScheduler.Schedule;
import chronosnexus.ResourceAllocator.Allocation;
import chronosnexus.ResourceAllocator.Site;
import chronosnexus.ResourceAllocator.StockPoint;

public final class PreventiveSupplyPlanner {
    private final ResourceAllocator allocator;
    private final MissionScheduler scheduler;

    public PreventiveSupplyPlanner(GalaxyGraph graph) {
        allocator = new ResourceAllocator(graph);
        scheduler = new MissionScheduler(graph);
    }

    public Plan plan(List<StockPoint> stocks, List<ResourceType> resourceOrder, List<Spacecraft> fleet,
                     long startHour, int horizonDays) {
        return planTogether(stocks, resourceOrder, fleet, startHour, horizonDays, List.of());
    }

    Plan planTogether(List<StockPoint> stocks, List<ResourceType> resourceOrder, List<Spacecraft> fleet,
                      long startHour, int horizonDays, List<Job> additionalJobs) {
        Allocation allocation = allocator.allocate(stocks, resourceOrder, startHour, horizonDays);
        Map<Site, StockPoint> stockBySite = new HashMap<>();
        for (StockPoint stock : stocks) {
            stockBySite.put(stock.site(), stock);
        }

        List<Job> jobs = new ArrayList<>(additionalJobs);
        Set<String> usedIds = new HashSet<>();
        additionalJobs.forEach(job -> usedIds.add(job.mission().id()));
        int nextId = 0;
        List<SupplyCandidate> candidates = new ArrayList<>();
        for (var proposal : allocation.proposals()) {
            double importance = stockBySite.get(proposal.destination()).resources().get(proposal.resource()).importance();
            String id;
            do {
                id = "supply-" + ++nextId;
            } while (!usedIds.add(id));
            Mission mission = new Mission(id, Mission.Type.RESUPPLY,
                    proposal.origin().location(), proposal.destination().location(), proposal.resource(),
                    proposal.amount(), (int) Math.round(1_000 * importance), importance, proposal.deadlineHour(),
                    new Mission.Requirements(0, 0, 0), Mission.Status.PENDING);
            jobs.add(new Job(mission, Optional.of(new StockReservations.Transfer(proposal.origin(), proposal.destination()))));
            candidates.add(new SupplyCandidate(mission, proposal));
        }
        // The allocator proposes amounts and endpoints. Only the selected itineraries reserve capacity.
        Schedule schedule = scheduler.scheduleJobs(jobs, fleet, startHour,
                new StockReservations(stocks, startHour, horizonDays));
        return new Plan(allocation, candidates, schedule);
    }

    public record SupplyCandidate(Mission mission, ResourceAllocator.SupplyProposal proposal) {
    }

    public record Plan(Allocation allocation, List<SupplyCandidate> candidates, Schedule schedule) {
        public Plan {
            candidates = List.copyOf(candidates);
        }
    }
}
