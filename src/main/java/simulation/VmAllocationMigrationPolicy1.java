package simulation;

import org.cloudsimplus.allocationpolicies.VmAllocationPolicy;
import org.cloudsimplus.allocationpolicies.VmAllocationPolicyAbstract;
import org.cloudsimplus.allocationpolicies.migration.VmAllocationPolicyMigration;
import org.cloudsimplus.allocationpolicies.migration.VmAllocationPolicyMigrationAbstract;
import org.cloudsimplus.allocationpolicies.migration.VmAllocationPolicyMigrationDynamicUpperThreshold;
import org.cloudsimplus.datacenters.Datacenter;
import org.cloudsimplus.hosts.Host;
import org.cloudsimplus.selectionpolicies.VmSelectionPolicy;
import org.cloudsimplus.util.TimeUtil;
import org.cloudsimplus.vms.HostResourceStats;
import org.cloudsimplus.vms.Vm;
import org.cloudsimplus.vms.VmResourceStats;
import org.cloudsimplus.vms.VmSimple;

import java.util.*;
import java.util.function.BiFunction;
import java.util.function.Predicate;
import java.util.stream.Collectors;


public class VmAllocationMigrationPolicy1 extends VmAllocationPolicyMigrationAbstract {

    private static final double SAFETY_PARAMETER  = 2.5;
    private static final double LOWER_THRESHOLD   = 0.20;
    private static final double FALLBACK_UPPER    = 0.80;
    private final Map<Vm, Host> savedAllocation;
    private boolean initialSnapshotDone = false;

    public VmAllocationMigrationPolicy1(VmSelectionPolicy vmSelectionPolicy) {
        super(vmSelectionPolicy);
        this.savedAllocation = new HashMap<>();
    }

    public VmAllocationMigrationPolicy1(VmSelectionPolicy vmSelectionPolicy, BiFunction<VmAllocationPolicy, Vm, Optional<Host>> findHostForVmFunction) {
        super(vmSelectionPolicy, findHostForVmFunction);
        savedAllocation = new HashMap<>();
    }

    @Override
    public double getOverUtilizationThreshold(Host host) {
        return computeUpperThreshold(host);
    }

    @Override
    public boolean isOverloaded(Host host) {
        return host.getCpuPercentUtilization() >  Math.max(0.5, computeUpperThreshold(host));
    }

    @Override
    public boolean isUnderloaded(Host host) {
        List<Vm> vms = host.getVmList();
        for (Vm vm : vms) {
            if (vm.getCpuUtilizationStats().count() < 12) return false;
        }
        return host.getCpuPercentUtilization() < LOWER_THRESHOLD;
    }

    @Override
    public boolean isUnderOrOverloaded() {
        return super.isUnderOrOverloaded();
    }

    @Override
    public boolean isParallelHostSearchEnabled() {
        return super.isParallelHostSearchEnabled();
    }

    private double computeUpperThreshold(Host host) {
        HostResourceStats
                stats = host.
                getCpuUtilizationStats();

        double totalMeanMips = 0;
        double totalVarianceMips = 0;
        for (Vm vm : host.getVmList()) {
            VmResourceStats stat = vm.getCpuUtilizationStats();
            if (stat.count() < 12) return FALLBACK_UPPER;
            double vmCapacity = vm.getTotalMipsCapacity();
            double vmMeanMips = stat.getMean() * vmCapacity;
            double vmStdDevMips = stat.getStandardDeviation() * vmCapacity;

            totalMeanMips += vmMeanMips;
            totalVarianceMips += vmStdDevMips * vmStdDevMips;
        }

        double hostCapacity = host.getTotalMipsCapacity();

        double mean = totalMeanMips / hostCapacity;
        double stdDev = Math.sqrt(totalVarianceMips) / hostCapacity;
        return Math.min(1.0, mean + SAFETY_PARAMETER * stdDev);
    }

    @Override
    protected Optional<Host> defaultFindHostForVm(Vm vm) {
        return getHostList().stream()
                .filter(h -> h != vm.getHost())
                .filter(h -> h.isSuitableForVm(vm))
                .filter(h -> h.getFreePesNumber() >= vm.getPesNumber())
                .filter(h -> !willBeOverloaded(h, vm))
                .max(Comparator.comparingDouble(h ->
                        predictUtilizationAfterPlacement(h, vm)));
    }

    private boolean willBeOverloaded(Host h, Vm vm) {
        double predictedUtil = predictUtilizationAfterPlacement(h, vm);
        return predictedUtil >= 1.0 ;
    }

    private double predictUtilizationAfterPlacement(Host h, Vm vm) {
        double currentMips = h.getCpuPercentUtilization() * h.getTotalMipsCapacity();
        double vmMips = vm.getTotalMipsCapacity() * vm.getCpuPercentUtilization();
        double predicted = (currentMips + vmMips) / h.getTotalMipsCapacity();
        return predicted;
    }

    @Override
    public Map<Vm, Host> getOptimizedAllocationMap(List<? extends Vm> vmList) {
            //if (!initialSnapshotDone) {
                printInitialPlacement();
                initialSnapshotDone = true;
            //}
            Set<Host> overloadedHosts = this.getOverloadedHosts();
            boolean overloaded = !overloadedHosts.isEmpty();;
            this.printOverUtilizedHosts(overloadedHosts);
            Map<Vm, Host> migrationMap = this.getMigrationMapFromOverloadedHosts(overloadedHosts);
            this.updateMigrationMapFromUnderloadedHosts(overloadedHosts, migrationMap);
            if (overloaded && migrationMap.isEmpty()) {
                this.hostSearchRetry();
            }


            return migrationMap;


    }

    private Set<Host> getOverloadedHosts() {
        return (Set)this.getHostList().stream().filter(this::isOverloaded).filter((host) -> host.getVmsMigratingOut().isEmpty()).collect(Collectors.toSet());
    }

    private void printOverUtilizedHosts(Set<Host> overloadedHosts) {
        if (!overloadedHosts.isEmpty() && LOGGER.isWarnEnabled()) {
            String hosts = (String)overloadedHosts.stream().map(this::overloadedHostToString).collect(Collectors.joining(System.lineSeparator()));
            LOGGER.warn("{}: VmAllocationPolicy: Overloaded hosts in {}:{}{}", new Object[]{this.getDatacenter().getSimulation().clockStr(), this.getDatacenter(), System.lineSeparator(), hosts});
        }

    }

    private String overloadedHostToString(Host host) {
        return "      Host %d (upper CPU threshold %.2f, current utilization: %.2f)".formatted(host.getId(), this.getOverUtilizationThreshold(host), host.getCpuPercentUtilization());
    }

    private Map<Vm, Host> getMigrationMapFromOverloadedHosts(Set<Host> overloadedHosts) {
        if (overloadedHosts.isEmpty()) {
            return new HashMap<>();
        } else {
            this.saveAllocation();
            Map<Vm, Host> migrationMap = new HashMap();

            try {
                List<Vm> vmsToMigrateList = this.getVmsToMigrateFromOverloadedHosts(overloadedHosts);
                this.sortByCpuUtilization(vmsToMigrateList, this.getDatacenter().getSimulation().clock());
                StringBuilder builder = new StringBuilder();

                for(Vm vm : vmsToMigrateList) {
                    VmAllocationPolicy targetVmAllocationPolicy = vmsToMigrateList.get(0).getLastTriedDatacenter().getVmAllocationPolicy();
                    targetVmAllocationPolicy.findHostForVm(vm).ifPresent((targetHost) -> {
                        this.addVmToMigrationMap(migrationMap, vm, targetHost);
                        this.appendVmMigrationMsgToStringBuilder(builder, vm, targetHost);
                    });
                }

                if (!migrationMap.isEmpty()) {
                    LOGGER.info("{}: {}: Reallocation of VMs from overloaded hosts: {}{}", new Object[]{this.getDatacenter().getSimulation().clockStr(), this.getClass().getSimpleName(), System.lineSeparator(), builder});
                }
            } finally {
                this.restoreAllocation();
            }

            return migrationMap;
        }
    }

    private void sortByCpuUtilization(List<? extends Vm> vmList, double simulationTime) {
        Comparator<Vm> comparator = Comparator.comparingDouble((vm) -> vm.getTotalCpuMipsUtilization(simulationTime));
        vmList.sort(comparator.reversed());
    }

    private List<Vm> getVmsToMigrateFromOverloadedHosts(Set<Host> overloadedHosts) {
        LinkedList<Vm> vmsToMigrateList = new LinkedList();

        for(Host host : overloadedHosts) {
            vmsToMigrateList.addAll(this.getVmsToMigrateFromOverloadedHost(host));
        }

        return vmsToMigrateList;
    }

    private List<Vm> getVmsToMigrateFromOverloadedHost(Host host) {
        LinkedList<Vm> vmsToMigrateList = new LinkedList();

        do {
            Optional<Vm> optionalVm = this.getVmSelectionPolicy().getVmToMigrate(host);
            if (optionalVm.isEmpty()) {
                break;
            }

            Vm vm = (Vm)optionalVm.get();
            vmsToMigrateList.add(vm);
            host.destroyTemporaryVm(vm);
        } while(this.isOverloaded(host));

        return vmsToMigrateList;
    }

    private <T extends Host> void addVmToMigrationMap(Map<Vm, T> migrationMap, Vm vm, T targetHost) {
        targetHost.createTemporaryVm(vm);
        migrationMap.put(vm, targetHost);
    }

    private void appendVmMigrationMsgToStringBuilder(StringBuilder builder, Vm vm, Host targetHost) {
        if (LOGGER.isInfoEnabled()) {
            builder.append("      ").append(vm).append(" will be migrated from ").append(vm.getHost()).append(" to ").append(targetHost).append(System.lineSeparator());
        }

    }

    private void restoreAllocation() {
        for(Host host : this.getHostList()) {
            host.destroyAllVms();
            host.reallocateMigratingInVms();
        }

        for(Vm vm : this.savedAllocation.keySet()) {
            Host host = (Host)this.savedAllocation.get(vm);
            if (host.createTemporaryVm(vm).fully()) {
                vm.setCreated(true);
            } else {
                LOGGER.error("VmAllocationPolicy: Couldn't restore {} on {}", vm, host);
            }
        }

    }

    private void saveAllocation() {
        this.savedAllocation.clear();

        for(Host host : this.getHostList()) {
            for(Vm vm : host.getVmList()) {
                if (!host.getVmsMigratingIn().contains(vm)) {
                    this.savedAllocation.put(vm, host);
                }
            }
        }

    }

    private void updateMigrationMapFromUnderloadedHosts(Set<Host> overloadedHosts, Map<Vm, Host> migrationMap) {
        List<Host> switchedOffHosts = this.getSwitchedOffHosts();
        Set<Host> ignoredSourceHosts = this.getIgnoredHosts(overloadedHosts, switchedOffHosts);
        ignoredSourceHosts.addAll(migrationMap.values());
        Set<Host> ignoredTargetHosts = this.getIgnoredHosts(overloadedHosts, switchedOffHosts);
        int numberOfHosts = this.getHostList().size();

        while(numberOfHosts != ignoredSourceHosts.size()) {
            Host underloadedHost = this.getUnderloadedHost(ignoredSourceHosts);
            if (Host.NULL.equals(underloadedHost)) {
                break;
            }

            LOGGER.info("{}: VmAllocationPolicy: Underloaded hosts: {}", this.getDatacenter().getSimulation().clockStr(), underloadedHost);
            ignoredSourceHosts.add(underloadedHost);
            ignoredTargetHosts.add(underloadedHost);
            List<? extends Vm> vmsToMigrateList = this.getVmsToMigrateFromUnderUtilizedHost(underloadedHost);
            if (!vmsToMigrateList.isEmpty()) {
                this.logVmsToBeReallocated(underloadedHost, vmsToMigrateList);
                Map<Vm, Host> newVmPlacement = this.getNewVmPlacementFromUnderloadedHost(vmsToMigrateList, ignoredTargetHosts);
                ignoredSourceHosts.addAll(this.extractHostListFromMigrationMap(newVmPlacement));
                if (!newVmPlacement.isEmpty()){
                    migrationMap.putAll(newVmPlacement);
                }
            }
        }

    }

    private Set<Host> getIgnoredHosts(Set<Host> overloadedHosts, List<Host> switchedOffHosts) {
        HashSet<Host> ignoredHostsSet = new HashSet();
        ignoredHostsSet.addAll(overloadedHosts);
        ignoredHostsSet.addAll(switchedOffHosts);
        return ignoredHostsSet;
    }

    private Host getUnderloadedHost(Set<? extends Host> excludedHosts) {
        return (Host)this.getHostList().stream().filter((host) -> !excludedHosts.contains(host)).filter(Host::isActive).filter(this::isUnderloaded).filter((host) -> host.getVmsMigratingIn().isEmpty()).filter(this::notAllVmsAreMigratingOut).min(Comparator.comparingDouble(Host::getCpuPercentUtilization)).orElse(Host.NULL);
    }

    private void logVmsToBeReallocated(Host underloadedHost, List<? extends Vm> migratingOutVms) {
        if (LOGGER.isInfoEnabled()) {
            LOGGER.info("{}: VmAllocationPolicy: VMs to be reallocated from the underloaded {}: {}", new Object[]{this.getDatacenter().getSimulation().clockStr(), underloadedHost, this.getVmIds(migratingOutVms)});
        }

    }

    private Map<Vm, Host> getNewVmPlacementFromUnderloadedHost(List<? extends Vm> vmsToMigrate, Set<? extends Host> excludedHosts) {
        HashMap<Vm, Host> migrationMap = new HashMap();
        this.sortByCpuUtilization(vmsToMigrate, this.getDatacenter().getSimulation().clock());

        for(Vm vm : vmsToMigrate) {
            Optional<Host> optional = this.findHostForVm(vm, (host) -> host.isActive() && !excludedHosts.contains(host));
            if (optional.isEmpty()) {
                LOGGER.warn("{}: VmAllocationPolicy: A new Host, which isn't also underloaded or won't be overloaded, couldn't be found to migrate {}. Migration of VMs from the underloaded {} cancelled.", new Object[]{this.getDatacenter().getSimulation().clockStr(), vm, vm.getHost()});
                return new HashMap();
            }

            this.addVmToMigrationMap(migrationMap, vm, (Host)optional.get());
        }

        return migrationMap;
    }

    private Optional<Host> findHostForVm(Vm vm, Predicate<Host> predicate) {
        return getHostList().stream()
                .filter(h -> !h.equals(vm.getHost()))
                .filter(h -> h.isActive())
                .filter(h -> h.isSuitableForVm(vm))
                .filter(predicate)
                .filter(h -> {
                    double predicted = predictUtilizationAfterPlacement(h, vm);
                    return predicted <= 1.0;
                })
                .max(Comparator.comparingDouble(h -> predictUtilizationAfterPlacement(h, vm)));
    }

    private boolean isNotHostOverloadedAfterAllocation(Host host, Vm vm) {

            double usagePercent = this.getHostCpuPercentRequested(host);
            boolean notOverloadedAfterAllocation = !willBeOverloaded(host, vm);
            double threshold = getOverUtilizationThreshold(host);
            LOGGER.debug("Host {} predicted usage {}, threshold {}", host.getId(), usagePercent, threshold);
            return notOverloadedAfterAllocation;
    }

    private double getHostCpuPercentRequested(Host host) {
        return this.getHostTotalRequestedMips(host) / host.getTotalMipsCapacity();
    }

    private double getHostTotalRequestedMips(Host host) {
        return host.getVmList().stream().mapToDouble(Vm::getTotalCpuMipsRequested).sum();
    }

    private boolean isHostOverloaded(Host host, double cpuUsagePercent) {
        return cpuUsagePercent > this.getOverUtilizationThreshold(host);
    }

    private List<Host> extractHostListFromMigrationMap(Map<Vm, Host> migrationMap) {
        return new ArrayList(migrationMap.values());
    }

    private boolean notAllVmsAreMigratingOut(Host host) {
        return host.getVmList().stream().anyMatch((vm) -> !vm.isInMigration());
    }

    private String getVmIds(List<? extends Vm> vmList) {
        return (String)vmList.stream().map((vm) -> String.valueOf(vm.getId())).collect(Collectors.joining(", "));
    }

    private void hostSearchRetry() {
        List<Datacenter> dcList = this.getDatacenter().getSimulation().getCis().getDatacenterList();
        double hostSearchRetryDelay = this.getDatacenter().getHostSearchRetryDelay();
        String msg = hostSearchRetryDelay > (double)0.0F ? "in " + TimeUtil.secondsToStr(hostSearchRetryDelay) : "as soon as possible";
        boolean singleDc = dcList.size() == 1;
//        String targetDcName = !singleDc && !this.getDatacenter().equals(this.targetMigrationDc) ? "on %s ".formatted(this.targetMigrationDc) : "";
//        LOGGER.warn("{}: {}: An under or overload situation was detected on {}, however there aren't suitable Hosts {}to manage that. Trying again {}.", new Object[]{this.getDatacenter().getSimulation().clock(), this.getClass().getSimpleName(), this.getDatacenter(), targetDcName, msg});
//        if (!singleDc) {
//            this.targetMigrationDcIndex = ++this.targetMigrationDcIndex % dcList.size();
//            this.targetMigrationDc = (Datacenter)dcList.get(this.targetMigrationDcIndex);
//        }

    }

    private void printInitialPlacement() {
        LOGGER.info("========== INITIAL VM PLACEMENT SNAPSHOT ==========");
        for (Host host : getHostList()) {
            if (!host.getVmList().isEmpty()) {
                LOGGER.info("Host {} [{} MIPS, {} MB RAM] CPU: {}, TH: {} -> VMs: {}",
                        host.getId(),
                        host.getTotalMipsCapacity(),
                        host.getRam().getCapacity(),
                        host.getCpuPercentUtilization(),
                        this.getOverUtilizationThreshold(host),
                        host.getVmList().stream()
                                .map(vm -> "VM" + vm.getId() +
                                        "(cpu=" + String.format("%.0f%%", vm.getCpuPercentUtilization()*100) +
                                        ", ram=" + vm.getRam().getCapacity() + "MB)")
                                .collect(Collectors.joining(", ")));
                LOGGER.info("Host {} - getCpuPercent={}, getRequested={}, threshold={}",
                        host.getId(),
                        host.getCpuPercentUtilization(),
                        getHostCpuPercentRequested(host),
                        getOverUtilizationThreshold(host));
            }
        }
        LOGGER.info("Total hosturi active: {}",
                getHostList().stream().filter(h -> !h.getVmList().isEmpty()).count());
        LOGGER.info("===================================================");
    }
}