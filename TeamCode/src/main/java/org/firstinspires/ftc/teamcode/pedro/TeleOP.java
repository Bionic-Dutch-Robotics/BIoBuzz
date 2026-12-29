package org.firstinspires.ftc.teamcode.pedro;

import com.qualcomm.hardware.lynx.LynxModule;
import com.qualcomm.robotcore.eventloop.opmode.LinearOpMode;
import com.qualcomm.robotcore.eventloop.opmode.TeleOp;
import com.qualcomm.robotcore.hardware.DcMotor;
import com.qualcomm.robotcore.hardware.DcMotorEx;
import com.qualcomm.robotcore.hardware.DcMotorSimple;
import com.qualcomm.robotcore.util.ElapsedTime;

import java.util.Arrays;

@TeleOp
public class TeleOP extends LinearOpMode {

    // ---------------- Tuning values ----------------
    private static final double GATE_CLOSED_POS = 0.19;
    private static final double GATE_OPEN_POS = 0.26;
    private static final double GATE_2ND_OPEN_POS = .34;
    private static final double GATE_2ND_CLOSED_POS = .14;
    private static final double FLOWERRAMP_POS_OPEN = 0.44;
    private static final double FLOWERRAMP_POS_CLOSED = 0.8;
    private static final double ADJUST_POS = 0.54;
    private static final double ADJUST_NECTAR_POS = .78;      // ticks/sec
    private static final double SHOOTER_IDLE_VELOCITY = 750;  // ticks/sec between sequences
    private static final double VELOCITY_TOLERANCE = 10;      // must be within +/- this of target to shoot
    private static final double STABLE_TIME_SEC = 0.05;       // must STAY within tolerance this long
    private static final double GATE_OPEN_TIME_SEC = 0.10;    // gate held open (ball leaves)
    private static final double GATE_CLOSE_TIME_SEC = 0.10;   // gate closed before re-spooling
    private static final double VELOCITY_WINDOW_SEC = 0.20;   // window for the exact velocity measurement
    private static final int SHOTS_PER_SEQUENCE = 4;

    // ---------------- Shooter state ----------------
    private double shooterVelocity = 1600;   // target velocity in ticks/sec
    private double commandedVelocity = -1;   // last velocity sent to the motors
    private double commandedGate = -1;       // last position sent to the gate

    private enum ShootState { IDLE, SPOOL_UP, OPEN_GATE, CLOSE_GATE }
    private ShootState shootState = ShootState.IDLE;
    private int shotsCompleted = 0;
    private final ElapsedTime timer = new ElapsedTime(); // time in current state
    private final double[] shotVelocities = new double[SHOTS_PER_SEQUENCE];

    private final VelocityMeter outtake1Meter = new VelocityMeter(VELOCITY_WINDOW_SEC);
    private final VelocityMeter outtake2Meter = new VelocityMeter(VELOCITY_WINDOW_SEC);

    // ---------------- Button toggles ----------------
    private boolean yDebounce = false;
    private boolean aDebounce = false;
    private boolean bDebounce = false;
    private boolean dpadDebounce = false;
    private boolean transferOn = false;
    private boolean intakeOn = false;

    @Override
    public void runOpMode() throws InterruptedException {
        Constants.create(hardwareMap);

        for (LynxModule hub : hardwareMap.getAll(LynxModule.class)) {
            hub.setBulkCachingMode(LynxModule.BulkCachingMode.MANUAL);
        }

        Constants.front_right.setDirection(DcMotorEx.Direction.REVERSE);
        Constants.back_right.setDirection(DcMotorEx.Direction.REVERSE);
        if (Constants.transfer != null) {
            Constants.transfer.setDirection(DcMotorSimple.Direction.REVERSE);
        }

        Constants.front_left.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);
        Constants.back_left.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);
        Constants.front_right.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);
        Constants.back_right.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);

        // Configure Outtake 1 as Master (PID Velocity) and Outtake 2 as Slave (Power Follower)
        if (Constants.Outtake != null) {
            Constants.Outtake.setDirection(DcMotorEx.Direction.REVERSE);
            Constants.Outtake.setMode(DcMotor.RunMode.RUN_USING_ENCODER);
        }
        if (Constants.Outtake2nd != null) {
            Constants.Outtake2nd.setDirection(DcMotorEx.Direction.REVERSE);
            Constants.Outtake2nd.setMode(DcMotor.RunMode.RUN_WITHOUT_ENCODER);
        }

        if (Constants.gate != null) {
            Constants.gate.setPosition(GATE_CLOSED_POS);
        }
        if (Constants.gate2nd != null) {
            Constants.gate2nd.setPosition(GATE_2ND_CLOSED_POS);
        }
        commandedGate = GATE_CLOSED_POS;

        if (Constants.flowerramp != null) {
            Constants.flowerramp.setPosition(FLOWERRAMP_POS_CLOSED);
        }

        if (Constants.adjust != null) {
            Constants.adjust.setPosition(ADJUST_POS);
        }

        waitForStart();
        if (isStopRequested()) return;

        while (opModeIsActive()) {
            for (LynxModule hub : hardwareMap.getAll(LynxModule.class)) {
                hub.clearBulkCache();
            }

            double outtake1Vel = (Constants.Outtake != null) ? outtake1Meter.update(Constants.Outtake.getCurrentPosition()) : 0.0;
            double outtake2Vel = (Constants.Outtake2nd != null) ? outtake2Meter.update(Constants.Outtake2nd.getCurrentPosition()) : 0.0;

            // ---------------- GAMEPAD 1: Drive, Intake & Flower Ramp ----------------
            double y = gamepad1.left_stick_y;
            double x = gamepad1.left_stick_x * 1.1; // counteract imperfect strafing
            double rx = gamepad1.right_stick_x;

            if (Math.abs(y) < 0.05) y = 0;
            if (Math.abs(x) < 0.05) x = 0;
            if (Math.abs(rx) < 0.05) rx = 0;

            double denominator = Math.max(Math.abs(y) + Math.abs(x) + Math.abs(rx), 1);
            Constants.front_left.setPower((y + x + rx) / denominator);
            Constants.back_left.setPower((y - x + rx) / denominator);
            Constants.front_right.setPower((y - x - rx) / denominator);
            Constants.back_right.setPower((y + x - rx) / denominator);

            // Intake control on Gamepad 1 (b button)
            if (gamepad1.b && !bDebounce) {
                intakeOn = !intakeOn;
                bDebounce = true;
            } else if (!gamepad1.b) {
                bDebounce = false;
            }
            if (Constants.Intake != null) {
                Constants.Intake.setPower(intakeOn ? 0.75 : 0);
            }

            // Flower Ramp control on Gamepad 1 bumpers (left_bumper = open, else closed)
            if (Constants.flowerramp != null) {
                if (gamepad1.left_bumper) {
                    Constants.flowerramp.setPosition(FLOWERRAMP_POS_OPEN);
                } else {
                    Constants.flowerramp.setPosition(FLOWERRAMP_POS_CLOSED);
                }
            }

            // ---------------- GAMEPAD 2: Mechanisms (Shooter, Gate, Transfer, Servos) ----------------
            // Shooter sequence on Gamepad 2 Y (cancel on X)
            if (gamepad2.y && !yDebounce && shootState == ShootState.IDLE) {
                shotsCompleted = 0;
                Arrays.fill(shotVelocities, 0);
                enterState(ShootState.SPOOL_UP);
                yDebounce = true;
            } else if (!gamepad2.y) {
                yDebounce = false;
            }

            if (gamepad2.x && shootState != ShootState.IDLE) {
                enterState(ShootState.IDLE);
            }

            switch (shootState) {
                case IDLE:
                    setShooter(SHOOTER_IDLE_VELOCITY);
                    setGate(gamepad2.right_bumper ? GATE_OPEN_POS : GATE_CLOSED_POS);
                    break;

                case SPOOL_UP:
                    setShooter(shooterVelocity);
                    setGate(GATE_CLOSED_POS);

                    if (Math.abs(outtake1Vel - shooterVelocity) > VELOCITY_TOLERANCE) {
                        timer.reset();
                    } else if (timer.seconds() >= STABLE_TIME_SEC) {
                        shotVelocities[shotsCompleted] = outtake1Vel;
                        setGate(GATE_OPEN_POS);
                        enterState(ShootState.OPEN_GATE);
                    }
                    break;

                case OPEN_GATE:
                    setShooter(shooterVelocity);
                    setGate(GATE_OPEN_POS);
                    if (timer.seconds() >= GATE_OPEN_TIME_SEC) {
                        shotsCompleted++;
                        enterState(ShootState.CLOSE_GATE);
                    }
                    break;

                case CLOSE_GATE:
                    setShooter(shooterVelocity);
                    setGate(GATE_CLOSED_POS);
                    if (timer.seconds() >= GATE_CLOSE_TIME_SEC) {
                        enterState(shotsCompleted < SHOTS_PER_SEQUENCE ? ShootState.SPOOL_UP : ShootState.IDLE);
                    }
                    break;
            }

            // Slave Outtake 2nd motor follows Master Outtake motor PID power output
            if (Constants.Outtake2nd != null && Constants.Outtake != null) {
                Constants.Outtake2nd.setPower(Constants.Outtake.getPower());
            }

            // Transfer toggle on Gamepad 2 (A button)
            if (gamepad2.a && !aDebounce) {
                transferOn = !transferOn;
                aDebounce = true;
            } else if (!gamepad2.a) {
                aDebounce = false;
            }
            if (Constants.transfer != null) {
                Constants.transfer.setPower(transferOn ? 1.0 : 0);
            }

            // Servos & Velocity adjustments on Gamepad 2
            if (Constants.adjust != null && gamepad2.dpad_left) {
                Constants.adjust.setPosition(ADJUST_POS);
            }

            if (gamepad2.dpad_up && !dpadDebounce) {
                shooterVelocity = Math.min(2500, shooterVelocity + 50);
                dpadDebounce = true;
            } else if (gamepad2.dpad_down && !dpadDebounce) {
                shooterVelocity = Math.max(0, shooterVelocity - 50);
                dpadDebounce = true;
            } else if (!gamepad2.dpad_up && !gamepad2.dpad_down) {
                dpadDebounce = false;
            }

            // ---------------- Telemetry ----------------
            telemetry.addData("State", shootState);
            telemetry.addData("Shots", "%d / %d", shotsCompleted, SHOTS_PER_SEQUENCE);
            telemetry.addData("Target velocity", "%.1f", shooterVelocity);
            telemetry.addData("Outtake 1 velocity", "%.1f", outtake1Vel);
            telemetry.addData("Outtake 1 error", "%.1f", outtake1Vel - shooterVelocity);
            telemetry.addData("Outtake 2 velocity", "%.1f", outtake2Vel);
            for (int i = 0; i < SHOTS_PER_SEQUENCE; i++) {
                telemetry.addData("Shot " + (i + 1) + " velocity", "%.1f", shotVelocities[i]);
            }
            telemetry.addData("Transfer", transferOn ? "ON" : "OFF");
            telemetry.addData("Intake", intakeOn ? "ON" : "OFF");
            if (Constants.flowerramp != null) {
                telemetry.addData("Flower Ramp Pos", Constants.flowerramp.getPosition());
            }
            telemetry.update();
        }
    }

    private void enterState(ShootState newState) {
        shootState = newState;
        timer.reset();
    }

    private void setShooter(double velocity) {
        if (velocity != commandedVelocity) {
            if (Constants.Outtake != null) Constants.Outtake.setVelocity(velocity);
            commandedVelocity = velocity;
        }
        if (Constants.Outtake2nd != null && Constants.Outtake != null) {
            Constants.Outtake2nd.setPower(Constants.Outtake.getPower());
        }
    }

    private void setGate(double position) {
        if (position != commandedGate) {
            if (position == GATE_OPEN_POS) {
                if (Constants.gate != null) Constants.gate.setPosition(GATE_OPEN_POS);
                if (Constants.gate2nd != null) Constants.gate2nd.setPosition(GATE_2ND_OPEN_POS);
            } else {
                if (Constants.gate != null) Constants.gate.setPosition(GATE_CLOSED_POS);
                if (Constants.gate2nd != null) Constants.gate2nd.setPosition(GATE_2ND_CLOSED_POS);
            }
            commandedGate = position;
        }
    }

    private static class VelocityMeter {
        private static final int SIZE = 256;
        private final long[] times = new long[SIZE];
        private final int[] positions = new int[SIZE];
        private final long windowNanos;
        private int start = 0;
        private int count = 0;

        VelocityMeter(double windowSec) {
            windowNanos = (long) (windowSec * 1e9);
        }

        double update(int position) {
            long now = System.nanoTime();

            int newest = (start + count) % SIZE;
            times[newest] = now;
            positions[newest] = position;
            if (count < SIZE) {
                count++;
            } else {
                start = (start + 1) % SIZE;
            }

            while (count > 2 && now - times[start] > windowNanos) {
                start = (start + 1) % SIZE;
                count--;
            }

            if (count < 2) return 0;
            double dt = (now - times[start]) / 1e9;
            if (dt <= 0) return 0;
            return (position - positions[start]) / dt;
        }
    }
}
