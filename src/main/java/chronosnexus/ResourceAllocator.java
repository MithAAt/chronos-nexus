package chronosnexus;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import chronosnexus.GalaxyGraph.IdentifiedRoute;
import chronosnexus.MinimumCostFlow.Arc;
import chronosnexus.MinimumCostFlow.Cost;

public final class ResourceAllocator {
    private static final RouteWeights TRANSPORT = new RouteWeights(1, 1, 1, 1, 0);
    private final GalaxyGraph graph;

    public ResourceAllocator(GalaxyGraph graph) {
        this.graph = Objects.requireNonNull(graph, "graph");
    }

    /** Plans resources in priority order, sharing the route budgets across the whole batch. */
    public Allocation allocate(List<StockPoint> stocks, List<ResourceType> resourceOrder,
                               long startHour, int horizonDays) {
        stocks = List.copyOf(stocks);
        resourceOrder = List.copyOf(resourceOrder);
        if (startHour < 0 || horizonDays < 0 || startHour > Long.MAX_VALUE - 24L * horizonDays) {
            throw new IllegalArgumentException("Invalid planning window");
        }
        if (new HashSet<>(resourceOrder).size() != resourceOrder.size()) {
            throw new IllegalArgumentException("Duplicate resource type");
        }
        Map<Planet, Integer> vertices = new HashMap<>();
        for (Planet planet : graph.getPlanets()) {
            vertices.put(planet, vertices.size());
        }
        Set<Site> sites = new HashSet<>();
        for (StockPoint stock : stocks) {
            if (!vertices.containsKey(stock.site().location()) || !sites.add(stock.site())) {
                throw new IllegalArgumentException("Stock points must be unique and registered in the graph");
            }
        }

        List<IdentifiedRoute> routes = new ArrayList<>();
        Map<Long, Long> routeBudget = new HashMap<>();
        for (Planet planet : graph.getPlanets()) {
            for (IdentifiedRoute edge : graph.getOutgoingIdentifiedRoutes(planet)) {
                Route route = edge.route();
                if (route.available() && route.maximumCapacity() > 0 && !route.source().equals(route.destination())) {
                    routes.add(edge);
                    routeBudget.put(edge.id(), (long) route.maximumCapacity());
                }
            }
        }
        List<SupplyProposal> proposals = new ArrayList<>();
        List<Need> needs = new ArrayList<>();
        for (ResourceType resource : resourceOrder) {
            allocateResource(stocks, resource, startHour, horizonDays, vertices, routes, routeBudget, proposals, needs);
        }
        return new Allocation(proposals, needs);
    }

    private static void allocateResource(List<StockPoint> stocks, ResourceType resource, long startHour,
                                         int horizonDays, Map<Planet, Integer> vertices,
                                         List<IdentifiedRoute> routes, Map<Long, Long> routeBudget,
                                         List<SupplyProposal> proposals, List<Need> needs) {
        int source = vertices.size();
        int sink = Math.incrementExact(source);
        MinimumCostFlow network = new MinimumCostFlow(Math.incrementExact(sink));
        Map<Arc, Site> suppliers = new HashMap<>();
        List<Demand> demands = new ArrayList<>();
        Map<Arc, Demand> demandArcs = new HashMap<>();
        for (StockPoint stock : stocks) {
            ResourceInventory inventory = stock.resources().get(resource);
            if (inventory == null) {
                continue;
            }
            var forecast = StockForecaster.forecast(inventory, horizonDays);
            int vertex = vertices.get(stock.site().location());
            if (forecast.dispatchableStock() > 0) {
                Arc edge = network.addArc(source, vertex, forecast.dispatchableStock(), Cost.ZERO);
                suppliers.put(edge, stock.site());
            }
            if (forecast.unmetDemand().signum() > 0) {
                long limit = forecast.unmetDemand().min(BigInteger.valueOf(inventory.storageCapacity())).longValueExact();
                long deadline = startHour + forecast.depletionHour().orElseThrow().longValueExact();
                Demand demand = new Demand(stock.site(), forecast.unmetDemand(), deadline);
                demands.add(demand);
                if (limit > 0) {
                    BigDecimal penalty = BigDecimal.ONE.subtract(BigDecimal.valueOf(inventory.importance()));
                    Arc edge = network.addArc(vertex, sink, limit, new Cost(penalty, BigDecimal.ZERO));
                    demandArcs.put(edge, demand);
                }
            }
        }
        Map<Arc, IdentifiedRoute> routeArcs = new HashMap<>();
        if (!suppliers.isEmpty() && !demandArcs.isEmpty()) {
            for (IdentifiedRoute edge : routes) {
                long budget = routeBudget.get(edge.id());
                if (budget > 0) {
                    Route route = edge.route();
                    Arc arc = network.addArc(vertices.get(route.source()), vertices.get(route.destination()), budget,
                            new Cost(BigDecimal.ZERO, TRANSPORT.score(route)));
                    routeArcs.put(arc, edge);
                }
            }
            network.solve(source, sink);
        }

        Map<Site, Long> assigned = new HashMap<>();
        Map<Site, Long> timely = new HashMap<>();
        for (List<Arc> path = network.findFlowPath(source, sink); !path.isEmpty();
                path = network.findFlowPath(source, sink)) {
            long amount = MinimumCostFlow.extract(path);
            Site origin = suppliers.get(path.getFirst());
            Demand demand = demandArcs.get(path.getLast());
            List<Long> routeIds = new ArrayList<>();
            BigDecimal hours = BigDecimal.ZERO;
            for (Arc arc : path.subList(1, path.size() - 1)) {
                IdentifiedRoute edge = routeArcs.get(arc);
                routeIds.add(edge.id());
                hours = hours.add(BigDecimal.valueOf(edge.route().travelTimeHours()));
                routeBudget.compute(edge.id(), (id, budget) -> budget - amount);
            }
            boolean fitsDeadline = hours.compareTo(BigDecimal.valueOf(demand.deadlineHour() - startHour)) <= 0;
            proposals.add(new SupplyProposal(resource, origin, demand.site(), amount, demand.deadlineHour(),
                    routeIds, hours, fitsDeadline));
            assigned.merge(demand.site(), amount, Long::sum);
            if (fitsDeadline) {
                timely.merge(demand.site(), amount, Long::sum);
            }
        }
        for (Demand demand : demands) {
            needs.add(new Need(resource, demand.site(), demand.amount(), demand.deadlineHour(),
                    assigned.getOrDefault(demand.site(), 0L), timely.getOrDefault(demand.site(), 0L)));
        }
    }

    public record Site(Planet location, Event.InventoryOwner owner) {
        public Site {
            Objects.requireNonNull(location, "location");
            Objects.requireNonNull(owner, "owner");
        }
    }

    public record StockPoint(Site site, Map<ResourceType, ResourceInventory> resources) {
        public StockPoint {
            Objects.requireNonNull(site, "site");
            resources = Map.copyOf(resources);
        }
    }

    public record SupplyProposal(ResourceType resource, Site origin, Site destination, long amount, long deadlineHour,
                                 List<Long> routeIds, BigDecimal expectedTravelHours, boolean fitsDeadlineByTravelTime) {
        public SupplyProposal {
            routeIds = List.copyOf(routeIds);
        }
    }

    public record Need(ResourceType resource, Site site, BigInteger shortage, long deadlineHour,
                       long allocated, long potentiallyTimely) {
        public BigInteger unallocated() {
            return shortage.subtract(BigInteger.valueOf(allocated));
        }

        public BigInteger notCoveredByTravelTime() {
            return shortage.subtract(BigInteger.valueOf(potentiallyTimely));
        }
    }

    public record Allocation(List<SupplyProposal> proposals, List<Need> needs) {
        public Allocation {
            proposals = List.copyOf(proposals);
            needs = List.copyOf(needs);
        }
    }

    private record Demand(Site site, BigInteger amount, long deadlineHour) {
    }
}
