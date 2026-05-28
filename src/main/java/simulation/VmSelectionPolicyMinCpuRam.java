package simulation;

import org.cloudsimplus.hosts.Host;
import org.cloudsimplus.selectionpolicies.VmSelectionPolicy;
import org.cloudsimplus.vms.Vm;

import java.util.Comparator;
import java.util.Optional;

public class VmSelectionPolicyMinCpuRam implements VmSelectionPolicy {
    @Override
    public Optional<Vm> getVmToMigrate(Host host) {
        return host.getMigratableVms().stream()
                .min(Comparator.comparingDouble(vm ->
                        vm.getCpuPercentUtilization() /
                                (vm.getRam().getCapacity() / 1024.0)));
    }
}