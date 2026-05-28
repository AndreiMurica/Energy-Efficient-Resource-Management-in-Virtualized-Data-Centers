package simulation;

import org.cloudsimplus.allocationpolicies.VmAllocationPolicyRoundRobin;
import org.cloudsimplus.allocationpolicies.migration.VmAllocationPolicyMigration;
import org.cloudsimplus.brokers.DatacenterBrokerSimple;
import org.cloudsimplus.cloudlets.Cloudlet;
import org.cloudsimplus.core.CloudSimPlus;
import org.cloudsimplus.datacenters.Datacenter;
import org.cloudsimplus.datacenters.DatacenterSimple;
import org.cloudsimplus.hosts.Host;
import org.cloudsimplus.power.PowerMeasurement;
import org.cloudsimplus.power.PowerMeter;
import org.cloudsimplus.vms.Vm;
import setup.DatacenterModel;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.cloudsimplus.vms.Vm.LOGGER;

public class BaseLineSimulation {

    public static void simulate() {
        AtomicInteger migrationsNumber = new AtomicInteger();
        CloudSimPlus simulation = new CloudSimPlus();
        simulation.addOnClockTickListener(e -> {
            if (e.getTime() >= 87000) {
                simulation.terminate();
            }
        });
        double[] totalEnergyJoules = {0.0};
        double[] lastTime = {0.0};

        DatacenterModel datacenterModel = new DatacenterModel(200, 3);
        simulation.addOnClockTickListener(e -> {
            double currentTime = e.getTime();
            double timeSpan = currentTime - lastTime[0];

            if (timeSpan > 0) {
                for (Host host : datacenterModel.getHostList()) {
                    if (host.isActive() && host.getVmList().size() > 0) {
                        totalEnergyJoules[0] += host.getPowerModel().getPower() * timeSpan;
                    }
                }
            }
            lastTime[0] = currentTime;
        });

        List<Vm> vms = datacenterModel.getVmList();
        List<Cloudlet> cloudlets = datacenterModel.getCloudletList();

        int count = Math.min(vms.size(), cloudlets.size());
        for (int i = 0; i < count; i++) {
            cloudlets.get(i).setVm(vms.get(i));
        }


        VmAllocationPolicyMigration allocationPolicy = new VmAllocationMigrationPolicy1(new VmSelectionPolicyMinCpuRam());
//        Datacenter datacenter = new DatacenterSimple(simulation, datacenterModel.getHostList(), new VmAllocationPolicyRoundRobin());
        Datacenter datacenter = new DatacenterSimple(simulation, datacenterModel.getHostList(), allocationPolicy);
        datacenter.enableMigrations();
        datacenter.setBandwidthPercentForMigration(0.5);
        datacenter.addOnVmMigrationFinishListener(info ->
                migrationsNumber.getAndIncrement());

        datacenter.setSchedulingInterval(300);

        DatacenterBrokerSimple broker = new DatacenterBrokerSimple(simulation);
        broker.submitVmList(vms);
        broker.submitCloudletList(cloudlets);
        PowerMeter powerMeter = new PowerMeter(simulation, datacenterModel.getHostList());
        simulation.start();

        var finished = broker.getCloudletFinishedList();
        //new CloudletsTableBuilder(broker.getCloudletFinishedList()).build();
        printEnergyReport(totalEnergyJoules[0]);
        System.out.printf("Number of VM migrations: %d%n", migrationsNumber.get());
    }
  /*
    private static void printEnergyReport(PowerMeter powerMeter, List<Host> hostList) {
        List<PowerMeasurement> measurements = powerMeter.getPowerMeasurements();
        double totalEnergy =0;
        int time=0;
        for (Host host : hostList) {
            List<PowerMeasurement> hostMeasurements = host.getPowerMeasurements();

            // Timpul dintre măsurători (scheduling interval = 300 secunde)
            double intervalSeconds = 300;

            for (PowerMeasurement measurement : hostMeasurements) {
                // CUM ȘTIM DACĂ ERA OPRIT LA MOMENTUL RESPECTIV?
                // Verificăm valoarea istorică înregistrată în acea secundă a simulării.
                // Dacă hostul era oprit la momentul X, measurement.getTotalPower() va fi EXACT 0.0
                double powerAtThatMoment = measurement.getTotalPower();

                if (powerAtThatMoment > 0.0) {
                    // Serverul era PORNIT în acel moment din trecut, deci îi calculăm energia:
                    totalEnergy += powerAtThatMoment;
                } else {
                    // Serverul era OPRIT la momentul respectiv!
                    // Nu adunăm nimic, consumul lui a fost zero wați în acest interval.
                    // Poți decommenta linia de mai jos dacă vrei să vezi exact când era oprit:
                    // System.out.println("Host " + host.getId() + " era OPRIT la o măsurătoare din trecut.");
                }
            }
        }

        System.out.printf("%n--- DETAILED ENERGY REPORT ---%n");
        System.out.printf("TOTAL POWER:       %.6f W%n", totalEnergy);
        System.out.println("--------------------------------");
    }
    */
  private static void printEnergyReport(double totalEnergyJoules) {
      double totalEnergyWh = totalEnergyJoules / 3600.0;
      double totalEnergyKWh = totalEnergyWh / 1000.0;

      System.out.printf("%n--- DETAILED ENERGY REPORT (ONLY ACTIVE HOSTS) ---%n");
      System.out.printf("TOTAL ENERGY CONSUMED: %.2f Joules%n", totalEnergyJoules);
      System.out.printf("TOTAL ENERGY CONSUMED: %.2f Wh%n", totalEnergyWh);
      System.out.printf("TOTAL ENERGY CONSUMED: %.2f kWh%n", totalEnergyKWh);
      System.out.println("--------------------------------------------------");
  }
}
