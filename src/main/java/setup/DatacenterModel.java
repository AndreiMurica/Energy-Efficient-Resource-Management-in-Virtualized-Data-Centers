package setup;
import org.cloudsimplus.cloudlets.Cloudlet;
import org.cloudsimplus.cloudlets.CloudletSimple;
import org.cloudsimplus.hosts.Host;
import org.cloudsimplus.hosts.HostSimple;
import org.cloudsimplus.power.models.PowerModelHostSimple;
import org.cloudsimplus.power.models.PowerModelHostSpec;
import org.cloudsimplus.resources.Pe;
import org.cloudsimplus.resources.PeSimple;
import org.cloudsimplus.schedulers.cloudlet.CloudletSchedulerTimeShared;
import org.cloudsimplus.schedulers.vm.VmSchedulerTimeShared;
import org.cloudsimplus.utilizationmodels.UtilizationModel;
import org.cloudsimplus.utilizationmodels.UtilizationModelDynamic;
import org.cloudsimplus.utilizationmodels.UtilizationModelPlanetLab;
import org.cloudsimplus.vms.Vm;
import org.cloudsimplus.vms.VmSimple;

import java.io.File;
import java.util.ArrayList;
import java.util.List;




public class DatacenterModel {

    private List<Host> hostList;
    private List<Vm> vmList;
    private List<Cloudlet> cloudletList;

    public DatacenterModel(int serversNo, int vmsNoPerType) {
       hostList = GeneratePowerHosts(serversNo);
       vmList = generateVmList(vmsNoPerType);
       cloudletList = generateCloudletList();
    }

    public List<Host> getHostList()     { return hostList; }
    public List<Vm>   getVmList()       { return vmList; }
    public List<Cloudlet> getCloudletList() { return cloudletList; }

    private List<Host> GeneratePowerHosts(int serversNo) {
        List<Host> hosts = new ArrayList<>();
        for (int i = 0; i < serversNo; i++) {
            hosts.add(createHost("power-specs/PowerModelSpecPowerHpProLiantMl110G4Xeon3040.txt", 3000, 2, 4096));
        }
        for (int i = 0; i < serversNo; i++) {
            hosts.add(createHost("power-specs/PowerModelSpecPowerHpProLiantMl110G5Xeon3075.txt", 2660, 2, 4096));
        }
        for (int i = 0; i < serversNo; i++) {
            hosts.add(createHost("power-specs/PowerModelSpecPowerIbmX3250XeonX3480.txt", 3067, 4, 8192));
        }
        for (int i = 0; i < serversNo; i++) {
            hosts.add(createHost("power-specs/PowerModelSpecPowerIbmX3550XeonX5675.txt", 3067, 6, 16384));
        }
        return hosts;
    }
 /*
    private HostSimple createHost(String specFile, int mips, int pes, long ramMB) {
        List<Pe> peList = new ArrayList<>();
        for (int i = 0; i < pes; i++) {
            peList.add(new PeSimple(mips));
        }
        HostSimple host = new HostSimple(ramMB, 100000, 1000000, peList);
        host.setPowerModel(PowerModelHostSpec.getInstance(specFile));
        host.setVmScheduler(new org.cloudsimplus.schedulers.vm.VmSchedulerTimeShared());
        host.enableUtilizationStats();
        return host;
    }
*/
    private HostSimple createHost(String specFile, int mips, int pes, long ramMB) {
        List<Pe> peList = new ArrayList<>();
        for (int i = 0; i < pes; i++) {
            peList.add(new PeSimple(mips));
        }

        // 1. Override the Host's suitability check.
        // We strictly check RAM, Bandwidth, and TOTAL Cores, but we completely
        // remove the theoretical MIPS limit to force oversubscription.
        HostSimple host = new HostSimple(ramMB, 100000, 1000000, peList) {
            @Override
            public boolean isSuitableForVm(Vm vm) {
                // Verificăm dacă RAM-ul liber al hostului acoperă nevoia VM-ului
                boolean hasEnoughRam = getRam().getAvailableResource() >= vm.getRam().getCapacity();

                // Verificăm dacă Bandwidth-ul liber al hostului acoperă nevoia VM-ului
                boolean hasEnoughBw = getBw().getAvailableResource() >= vm.getBw().getCapacity();

                // Verificăm dacă numărul total de nuclee fizice acoperă nucleele cerute
                boolean hasEnoughPes = getWorkingPesNumber() >= vm.getPesNumber();

                return hasEnoughRam && hasEnoughBw && hasEnoughPes;
            }

        };

        host.setPowerModel(PowerModelHostSpec.getInstance(specFile));

        // 2. Override the Scheduler's internal check.
        // This allows the TimeShared scheduler to dynamically degrade and share MIPS
        // without rejecting the VM during the initial allocation phase.
        host.setVmScheduler(new org.cloudsimplus.schedulers.vm.VmSchedulerTimeShared());

        host.enableUtilizationStats();
        return host;
    }

    private List<Vm> generateVmList(int vmCountPerType) {
        List<Vm> vms = new ArrayList<>();
        for (int i = 0; i < vmCountPerType; i++) {
            Vm vm = createVm(vms.size(), 2500, 4, 2700, 60000);
            vm.enableUtilizationStats();
            vms.add(vm);
        }
        for (int i = 0; i < vmCountPerType; i++) {
            Vm vm = createVm(vms.size(), 2000, 2, 1740, 40000);
            vm.enableUtilizationStats();
            vms.add(vm);
        }
        for (int i = 0; i < vmCountPerType; i++) {
            Vm vm = createVm(vms.size(), 1000, 1, 1740, 20000);
            vm.enableUtilizationStats();
            vms.add(vm);
        }
        for (int i = 0; i < vmCountPerType; i++) {
            Vm vm = createVm(vms.size(), 500, 1, 613, 10000);
            vm.enableUtilizationStats();
            vms.add(vm);
        }
        return vms;
    }

    private Vm createVm(int id, int mips, int pes, int ramMB, int size) {
        int bw   = 100000;
        Vm vm = new VmSimple(id, mips, pes);
        vm.setRam(ramMB).setBw(bw).setSize(size);
        vm.setCloudletScheduler(new CloudletSchedulerTimeShared());
        return vm;
    }

    private List<String> fileNames(String folder) {
        File foler = new File(folder);
        List<String> fileNames = new ArrayList<>();
        for (File file : foler.listFiles()) {
            if (file.isFile()) {
                fileNames.add(file.getName());
            }
        }
        return fileNames;
    }

    private List<Cloudlet>  generateCloudletList() {
        List<String> fileNames = fileNames("src\\main\\resources\\workload\\planetlab-workload-traces\\20110303");
        List<Cloudlet> cloudlets = new ArrayList<>();
        int id=0;
        for (int i=0;i<12;i++) {
            String fileName = fileNames.get(i);
            UtilizationModelPlanetLab utilizationModel = new UtilizationModelPlanetLab("workload\\planetlab-workload-traces\\20110303\\" + fileName, 300);
            Cloudlet cloudlet = new CloudletSimple(Long.MAX_VALUE, 1, utilizationModel);
//            cloudlet.setUtilizationModelRam(utilizationModel);
//            cloudlet.setUtilizationModelBw(utilizationModel);
            cloudlet.setUtilizationModelRam(new UtilizationModelDynamic(0.1)); // 50% of VM RAM
            cloudlet.setUtilizationModelBw(new UtilizationModelDynamic(0.1));  // 10% of VM BW
            cloudlet.setLifeTime(86400);
            //set size?
            cloudlet.setId(id++);
            cloudlets.add(cloudlet);
        }
        return cloudlets;
    }

}
