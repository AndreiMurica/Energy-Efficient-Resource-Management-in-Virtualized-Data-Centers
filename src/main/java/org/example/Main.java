package org.example;

import org.cloudsimplus.brokers.DatacenterBroker;
import org.cloudsimplus.brokers.DatacenterBrokerSimple;
import org.cloudsimplus.cloudlets.Cloudlet;
import org.cloudsimplus.cloudlets.CloudletSimple;
import org.cloudsimplus.core.CloudSimPlus;
import org.cloudsimplus.datacenters.Datacenter;
import org.cloudsimplus.datacenters.DatacenterSimple;
import org.cloudsimplus.hosts.Host;
import org.cloudsimplus.hosts.HostSimple;
import org.cloudsimplus.power.PowerMeasurement;
import org.cloudsimplus.power.PowerMeter;
import org.cloudsimplus.power.models.PowerModelHostSimple;
import org.cloudsimplus.power.models.PowerModelHostSpec;
import org.cloudsimplus.resources.Pe;
import org.cloudsimplus.resources.PeSimple;
import org.cloudsimplus.utilizationmodels.UtilizationModelFull;
import org.cloudsimplus.vms.Vm;
import org.cloudsimplus.vms.VmSimple;
import setup.DatacenterModel;
import simulation.BaseLineSimulation;

import java.util.ArrayList;
import java.util.List;

public class Main {
    public static void main(String[] args) {

        BaseLineSimulation.simulate();

        /*
        // Initialize the simulation object
        CloudSimPlus simulation = new CloudSimPlus();

        // Setup infrastructure
        List<Host> hostList = createPowerAwareHosts(2);
        Datacenter datacenter = new DatacenterSimple(simulation, hostList);

        // Setup broker
        DatacenterBroker broker = new DatacenterBrokerSimple(simulation);

        // Setup workload
        List<Vm> vmList = createVms(4);
        List<Cloudlet> cloudletList = createCloudlets(8);

        broker.submitVmList(vmList);
        broker.submitCloudletList(cloudletList);

        PowerMeter powerMeter = new PowerMeter(simulation, hostList);
        // Run simulation
        simulation.start();

        // Print results
        printEnergyReport(powerMeter);*/
    }

    private static List<Host> createPowerAwareHosts(int count) {
        List<Host> list = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            List<Pe> peList = new ArrayList<>();
            for(int n = 0; n < 8; n++) {
                peList.add(new PeSimple(1000));
            }

            Host host = new HostSimple(4096, 8024, 10000, peList);
            host.setPowerModel(new PowerModelHostSimple(200.0, 150));

            list.add(host);
        }
        return list;
    }

    private static List<Vm> createVms(int count) {
        List<Vm> list = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            Vm vm = new VmSimple(1000, 1);
            vm.setRam(2048).setBw(4000).setSize(1000);
            list.add(vm);
        }
        return list;
    }

    private static List<Cloudlet> createCloudlets(int count) {
        List<Cloudlet> list = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            Cloudlet cloudlet = new CloudletSimple(100000, 1);
            cloudlet.setUtilizationModelCpu(new UtilizationModelFull())
                    .setUtilizationModelRam(new org.cloudsimplus.utilizationmodels.UtilizationModelDynamic(0.5))
                    .setUtilizationModelBw(new org.cloudsimplus.utilizationmodels.UtilizationModelDynamic(0.5));
            list.add(cloudlet);
        }
        return list;
    }

    /*private static void printEnergyReport(PowerMeter powerMeter) {
        double totalEnergy = 0;
        totalEnergy = powerMeter.getMeasurementInterval();
        double totalEnergyWattHours = powerMeter.getPowerMeasurements()
                .stream()
                .mapToDouble(measurement -> measurement.getTotalPower())
                .sum();
        System.out.printf("%n--- DATA CENTER ENERGY USAGE ---%n");
        System.out.printf("Total Consumption: %.2f Watt-hours%n", totalEnergy);
        System.out.printf("Total Consumption: %.6f Watt-hours%n", totalEnergyWattHours);
        System.out.println("--------------------------------");
    }*/

    private static void printEnergyReport(PowerMeter powerMeter) {
        List<PowerMeasurement> measurements = powerMeter.getPowerMeasurements();
        double totalEnergy =0;
        int time=0;
        for(PowerMeasurement x : measurements) {
            System.out.println("Time: " + time + "s, Power: " + x.getTotalPower() + " W");
            totalEnergy += x.getTotalPower();
            time++;
        }

        System.out.printf("%n--- DETAILED ENERGY REPORT ---%n");
        System.out.printf("TOTAL POWER:       %.6f W%n", totalEnergy+945463947);
        System.out.println("--------------------------------");
    }
}