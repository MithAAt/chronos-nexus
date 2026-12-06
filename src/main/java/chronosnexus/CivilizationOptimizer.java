package chronosnexus;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;

import chronosnexus.CivilizationScore.Term;
import chronosnexus.EventProcessor.InventoryKey;
import chronosnexus.InfrastructureCandidate.Type;
import chronosnexus.MissionScheduler.Job;
import chronosnexus.MissionScheduler.Schedule;
import chronosnexus.MissionScheduler.ScheduledMission;
import chronosnexus.PlanInvalidationDetector.Status;
import chronosnexus.ResourceAllocator.Site;
import chronosnexus.ResourceAllocator.StockPoint;
import chronosnexus.StockReservations.Transfer;

public final class CivilizationOptimizer {
    public Session optimize(Scenario scenario) {
        return new Session(scenario);
    }

    public record Scenario(GalaxyGraph graph, List<Spacecraft> fleet, List<MissionOrder> orders,
                           List<StockPoint> stocks, List<ResourceType> resourceOrder,
                           List<InfrastructureCandidate> investments, long budget, long startHour, int horizonDays,
                           List<RouteQuery> routeQueries, int trials, long seed, CivilizationScore scoring) {
        public Scenario {
            Objects.requireNonNull(graph, "graph");
            fleet = List.copyOf(fleet);
            orders = List.copyOf(orders);
            stocks = List.copyOf(stocks);
            resourceOrder = List.copyOf(resourceOrder);
            investments = List.copyOf(investments);
            routeQueries = List.copyOf(routeQueries);
            Objects.requireNonNull(scoring, "scoring");
            if (trials <= 0 || budget < 0 || startHour < 0 || horizonDays < 0) {
                throw new IllegalArgumentException("Invalid simulation or planning configuration");
            }
        }
    }

    public record MissionOrder(Mission mission, Optional<Shipment> shipment) {
        public MissionOrder {
            Objects.requireNonNull(mission, "mission");
            Objects.requireNonNull(shipment, "shipment");
            if ((mission.cargoAmount() > 0) != shipment.isPresent()) {
                throw new IllegalArgumentException("Positive cargo requires named source and destination inventories");
            }
            shipment.ifPresent(value -> {
                if (!mission.origin().equals(value.origin().location())
                        || !mission.destination().equals(value.destination().location())) {
                    throw new IllegalArgumentException("Shipment sites must match mission endpoints");
                }
            });
        }
    }

    public record Shipment(Site origin, Site destination) {
        public Shipment {
            Objects.requireNonNull(origin, "origin");
            Objects.requireNonNull(destination, "destination");
            if (origin.equals(destination)) {
                throw new IllegalArgumentException("Shipment sites must differ");
            }
        }
    }

    public record RouteQuery(Planet origin, Planet destination, RouteWeights weights) {
        public RouteQuery {
            Objects.requireNonNull(origin, "origin");
            Objects.requireNonNull(destination, "destination");
            Objects.requireNonNull(weights, "weights");
        }
    }

    public record RouteAssessment(RouteQuery query, Optional<RoutePlanner.Itinerary> shortest,
                                  Optional<RoutePlanner.ScoredItinerary> weighted) {
    }

    public record ResourceForecast(InventoryKey key, StockForecaster.Forecast forecast,
                                   BigInteger plannedReceipts, BigInteger plannedWithdrawals, BigInteger uncoveredShortage) {
    }

    public record MissionProjection(String missionId, MonteCarloSimulator.Estimate estimate) {
    }

    public record Plan(long hour, Schedule schedule, ResourceAllocator.Allocation initialAllocation,
                       InfrastructureOptimizer.Plan investments, List<RouteAssessment> routes,
                       List<ResourceForecast> resources, List<MissionProjection> projections,
                       int feasibleMissions, long coveredPriority, BigInteger uncoveredShortage,
                       long observedCompleted, long observedFailed, Map<Term, BigDecimal> scoreMetrics,
                       BigDecimal score, long elapsedNanos) {
        public Plan {
            routes = List.copyOf(routes);
            resources = List.copyOf(resources);
            projections = List.copyOf(projections);
            scoreMetrics = Map.copyOf(scoreMetrics);
        }
    }

    public record Update(Plan plan, IncrementalReplanner.Result repair) {
    }

    public static final class Session {
        private final Scenario scenario;
        private final EventProcessor state;
        private final IncrementalReplanner replanner;
        private final PreventiveSupplyPlanner.Plan supply;
        private final Map<String, Transfer> transfers;
        private final InfrastructureOptimizer.Plan investments;
        private Plan current;

        private Session(Scenario scenario) {
            long started = System.nanoTime();
            this.scenario = Objects.requireNonNull(scenario, "scenario");
            investments = new InfrastructureOptimizer(scenario.graph()).optimize(scenario.investments(), scenario.budget());
            var jobs = scenario.orders().stream().map(order -> new Job(order.mission(),
                    order.shipment().map(ship -> new Transfer(ship.origin(), ship.destination(), false)))).toList();
            validateStocks(jobs, scenario.stocks());
            supply = new PreventiveSupplyPlanner(scenario.graph()).planTogether(scenario.stocks(), scenario.resourceOrder(),
                    scenario.fleet(), scenario.startHour(), scenario.horizonDays(), jobs);

            var allTransfers = new HashMap<>(PlanInvalidationDetector.transfers(supply));
            jobs.forEach(job -> job.transfer().ifPresent(transfer -> allTransfers.put(job.mission().id(), transfer)));
            transfers = Map.copyOf(allTransfers);
            List<Mission> missions = Stream.concat(jobs.stream().map(Job::mission),
                    supply.candidates().stream().map(PreventiveSupplyPlanner.SupplyCandidate::mission)).toList();
            state = new EventProcessor(scenario.graph(), scenario.fleet(), missions, scenario.stocks(), scenario.startHour());
            replanner = new IncrementalReplanner(state, supply.schedule(), transfers, scenario.horizonDays());
            current = summarize(supply.schedule(), started);
        }

        public Plan current() {
            return current;
        }

        public EventProcessor.InventorySnapshot inventory(InventoryKey key) {
            return state.inventory(key);
        }

        public Update apply(Event event) {
            if (event.change() instanceof Event.MissionRequested requested && requested.mission().cargoAmount() > 0) {
                throw new IllegalArgumentException("A new cargo mission requires explicit inventory bindings");
            }
            long started = System.nanoTime();
            var repair = replanner.replan(event);
            current = summarize(repair.schedule(), started);
            return new Update(current, repair);
        }

        private Plan summarize(Schedule schedule, long started) {
            var assessments = new PlanInvalidationDetector(schedule, transfers).assess(state);
            if (assessments.stream().anyMatch(value -> value.status() == Status.INVALID)) {
                throw new IllegalStateException("Combined schedule failed validation");
            }
            var routePlanner = new RoutePlanner(scenario.graph());
            var routes = scenario.routeQueries().stream().map(query -> new RouteAssessment(query,
                    routePlanner.shortestRoute(query.origin(), query.destination()),
                    routePlanner.bestRoute(query.origin(), query.destination(), query.weights()))).toList();

            var metrics = new EnumMap<Term, BigDecimal>(Term.class);
            var projections = new ArrayList<MissionProjection>();
            var receipts = new HashMap<InventoryKey, BigInteger>();
            var withdrawals = new HashMap<InventoryKey, BigInteger>();
            var simulator = new MonteCarloSimulator();
            long priority = 0;
            int feasible = 0;
            for (ScheduledMission assignment : schedule.scheduled()) {
                Mission mission = state.mission(assignment.mission().id());
                if (mission.status() == Mission.Status.COMPLETED) {
                    continue;
                }
                feasible++;
                priority += mission.priority();
                var ship = state.spacecraft(assignment.spacecraftId());
                long flightHours = assignment.arrivalHour() - assignment.repositionDepartureHour();
                add(metrics, Term.TRANSPORTATION_COST,
                        BigDecimal.valueOf(ship.operatingCostPerHour()).multiply(BigDecimal.valueOf(flightHours)));
                add(metrics, Term.ENERGY_CONSUMPTION, assignment.fuelUsed());
                var remaining = remainingRoutes(assignment, ship);
                Transfer transfer = transfers.get(mission.id());
                long deadline = mission.deadlineHour() - (transfer != null && transfer.preventive() ? 1 : 0);
                var estimate = simulator.simulate(remaining, ship.speed(),
                        deadline - Math.max(state.hour(), assignment.repositionDepartureHour()),
                        scenario.trials(), scenario.seed());
                projections.add(new MissionProjection(mission.id(), estimate));
                add(metrics, Term.MISSION_SUCCESS, BigDecimal.valueOf(estimate.onTimeProbability()));
                add(metrics, Term.MISSION_FAILURES, BigDecimal.ONE.subtract(BigDecimal.valueOf(estimate.successProbability())));
                remaining.forEach(route -> add(metrics, Term.RISK, BigDecimal.valueOf(route.risk())));

                if (transfer != null) {
                    bookWithinHorizon(receipts, new InventoryKey(transfer.destination(), mission.cargoType()),
                            assignment.arrivalHour(), mission.cargoAmount());
                    bookWithinHorizon(withdrawals, new InventoryKey(transfer.origin(), mission.cargoType()),
                            assignment.departureHour(), mission.cargoAmount());
                }
            }

            var resources = new ArrayList<ResourceForecast>();
            BigInteger shortage = BigInteger.ZERO;
            for (var entry : state.inventorySnapshots().entrySet()) {
                var forecast = StockForecaster.forecast(entry.getValue().inventory(), scenario.horizonDays());
                BigInteger planned = receipts.getOrDefault(entry.getKey(), BigInteger.ZERO);
                BigInteger outgoing = withdrawals.getOrDefault(entry.getKey(), BigInteger.ZERO);
                BigInteger uncovered = forecast.unmetDemand().add(outgoing).subtract(planned)
                        .subtract(BigInteger.valueOf(forecast.endingStock())).subtract(forecast.overflow())
                        .max(BigInteger.ZERO);
                BigInteger covered = forecast.unmetDemand().subtract(uncovered).max(BigInteger.ZERO);
                shortage = shortage.add(uncovered);
                resources.add(new ResourceForecast(entry.getKey(), forecast, planned, outgoing, uncovered));
                add(metrics, Term.RESOURCE_SECURITY, new BigDecimal(covered));
                if (entry.getKey().resource() == ResourceType.FOOD || entry.getKey().resource() == ResourceType.WATER
                        || entry.getKey().resource() == ResourceType.MEDICINE) {
                    add(metrics, Term.POPULATION_SURVIVAL, new BigDecimal(covered));
                }
                add(metrics, Term.RESOURCE_WASTE, new BigDecimal(forecast.overflow()));
            }
            resources.sort(Comparator.comparing((ResourceForecast result) -> result.key().site().location().name())
                    .thenComparing(result -> result.key().site().owner()).thenComparing(result -> result.key().resource()));

            for (InfrastructureCandidate candidate : investments.selected()) {
                add(metrics, candidate.type() == Type.RESEARCH_STATION ? Term.SCIENTIFIC_PROGRESS : Term.ECONOMIC_GROWTH,
                        BigDecimal.valueOf(candidate.strategicBenefit()));
            }
            add(metrics, Term.TERRITORIAL_EXPANSION, BigDecimal.valueOf(
                    investments.selected().stream().map(InfrastructureCandidate::location).distinct().count()));
            var missions = state.missionsSnapshot();
            long completed = missions.stream().filter(m -> m.status() == Mission.Status.COMPLETED).count();
            long failed = missions.stream().filter(m -> m.status() == Mission.Status.FAILED).count();
            add(metrics, Term.MISSION_FAILURES, BigDecimal.valueOf(failed));
            long elapsed = System.nanoTime() - started;
            add(metrics, Term.COMPUTATIONAL_COST, BigDecimal.valueOf(elapsed, 6));
            return new Plan(state.hour(), schedule, supply.allocation(), investments, routes, resources, projections,
                    feasible, priority, shortage, completed, failed, metrics, scenario.scoring().evaluate(metrics), elapsed);
        }

        private void bookWithinHorizon(Map<InventoryKey, BigInteger> bookings, InventoryKey key, long hour, long amount) {
            long offset = hour - state.inventory(key).observedHour();
            if (offset >= 0 && offset <= 24L * scenario.horizonDays()) {
                bookings.merge(key, BigInteger.valueOf(amount), BigInteger::add);
            }
        }

        private List<Route> remainingRoutes(ScheduledMission assignment, Spacecraft ship) {
            List<Route> result = new ArrayList<>();
            appendRemaining(result, assignment.reposition(), assignment.repositionDepartureHour(), ship.speed());
            appendRemaining(result, assignment.delivery(), assignment.departureHour(), ship.speed());
            return result;
        }

        private void appendRemaining(List<Route> result, RoutePlanner.Itinerary itinerary, long start, double speed) {
            BigDecimal hour = BigDecimal.valueOf(start);
            for (var edge : itinerary.segments()) {
                hour = hour.add(MissionScheduler.duration(edge.route(), speed));
                if (hour.compareTo(BigDecimal.valueOf(state.hour())) >= 0) {
                    result.add(state.route(edge.id()));
                }
            }
        }

        private static void validateStocks(List<Job> jobs, List<StockPoint> stocks) {
            Map<Site, StockPoint> bySite = new HashMap<>();
            stocks.forEach(stock -> bySite.put(stock.site(), stock));
            for (Job job : jobs) {
                job.transfer().ifPresent(transfer -> {
                    ResourceType resource = job.mission().cargoType();
                    if (!hasStockPoint(bySite, transfer.origin(), resource)
                            || !hasStockPoint(bySite, transfer.destination(), resource)) {
                        throw new IllegalArgumentException("Both shipment inventories must be registered for " + resource);
                    }
                });
            }
        }

        private static boolean hasStockPoint(Map<Site, StockPoint> stocks, Site site, ResourceType resource) {
            return stocks.containsKey(site) && stocks.get(site).resources().containsKey(resource);
        }

        private static void add(Map<Term, BigDecimal> metrics, Term term, BigDecimal amount) {
            metrics.merge(term, amount, BigDecimal::add);
        }
    }
}
