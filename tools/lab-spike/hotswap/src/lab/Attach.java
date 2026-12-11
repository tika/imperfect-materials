package lab;

import com.sun.tools.attach.VirtualMachine;

/** Usage: java -cp agent.jar lab.Attach PID /path/agent.jar "agent args" */
public final class Attach {
    public static void main(String[] args) throws Exception {
        long t0 = System.nanoTime();
        VirtualMachine vm = VirtualMachine.attach(args[0]);
        try {
            vm.loadAgent(args[1], args[2]);
        } finally {
            vm.detach();
        }
        System.out.printf("attach+loadAgent took %.1f ms%n", (System.nanoTime() - t0) / 1e6);
    }
}
