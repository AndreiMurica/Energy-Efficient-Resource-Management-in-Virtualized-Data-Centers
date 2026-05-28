package simulation;

import org.cloudsimplus.allocationpolicies.VmAllocationPolicy;
import org.cloudsimplus.allocationpolicies.migration.VmAllocationPolicyMigration;
import org.cloudsimplus.allocationpolicies.migration.VmAllocationPolicyMigrationDynamicUpperThreshold;
import org.cloudsimplus.allocationpolicies.migration.VmAllocationPolicyMigrationDynamicUpperThresholdFirstFit;
import org.cloudsimplus.autoscaling.VerticalVmScaling;
import org.cloudsimplus.datacenters.Datacenter;
import org.cloudsimplus.hosts.Host;
import org.cloudsimplus.hosts.HostSuitability;
import org.cloudsimplus.selectionpolicies.VmSelectionPolicy;
import org.cloudsimplus.vms.Vm;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiFunction;

public class VmAllocationPolicy2 implements VmAllocationPolicyMigrationDynamicUpperThreshold {


    @Override
    public VmAllocationPolicyMigrationDynamicUpperThreshold setFallbackVmAllocationPolicy(VmAllocationPolicyMigration vmAllocationPolicyMigration) {
        return null;
    }

    @Override
    public VmAllocationPolicyMigration getFallbackVmAllocationPolicy() {
        return null;
    }

    @Override
    public double getSafetyParameter() {
        return 0;
    }

    @Override
    public double computeHostUtilizationMeasure(Host host) throws IllegalStateException {
        return 0;
    }

    @Override
    public boolean isUnderloaded() {
        return false;
    }

    @Override
    public boolean isUnderloaded(Host host) {
        return false;
    }

    @Override
    public boolean isOverloaded() {
        return false;
    }

    @Override
    public boolean isOverloaded(Host host) {
        return false;
    }

    @Override
    public double getOverUtilizationThreshold(Host host) {
        return 0;
    }

    @Override
    public VmAllocationPolicy setVmSelectionPolicy(VmSelectionPolicy vmSelectionPolicy) {
        return null;
    }

    @Override
    public VmSelectionPolicy getVmSelectionPolicy() {
        return null;
    }

    @Override
    public double getUnderUtilizationThreshold() {
        return 0;
    }

    @Override
    public void setUnderUtilizationThreshold(double v) {

    }

    @Override
    public boolean isUnderOrOverloaded() {
        return VmAllocationPolicyMigrationDynamicUpperThreshold.super.isUnderOrOverloaded();
    }

    @Override
    public Datacenter getDatacenter() {
        return null;
    }

    @Override
    public VmAllocationPolicy setDatacenter(Datacenter datacenter) {
        return null;
    }

    @Override
    public HostSuitability allocateHostForVm(Vm vm) {
        return null;
    }

    @Override
    public HostSuitability allocateHostForVm(Vm vm, Host host) {
        return null;
    }

    @Override
    public <T extends Vm> List<T> allocateHostForVm(Collection<T> collection) {
        return List.of();
    }

    @Override
    public boolean scaleVmVertically(VerticalVmScaling verticalVmScaling) {
        return false;
    }

    @Override
    public void deallocateHostForVm(Vm vm) {

    }

    @Override
    public VmAllocationPolicy setFindHostForVmFunction(BiFunction<VmAllocationPolicy, Vm, Optional<Host>> biFunction) {
        return null;
    }

    @Override
    public <T extends Host> List<T> getHostList() {
        return List.of();
    }

    @Override
    public Map<Vm, Host> getOptimizedAllocationMap(List<? extends Vm> list) {
        return Map.of();
    }

    @Override
    public Optional<Host> findHostForVm(Vm vm) {
        return Optional.empty();
    }

    @Override
    public boolean isVmMigrationSupported() {
        return false;
    }

    @Override
    public boolean isParallelHostSearchEnabled() {
        return VmAllocationPolicyMigrationDynamicUpperThreshold.super.isParallelHostSearchEnabled();
    }

    @Override
    public int getHostCountForParallelSearch() {
        return 0;
    }

    @Override
    public VmAllocationPolicy setHostCountForParallelSearch(int i) {
        return null;
    }
}
