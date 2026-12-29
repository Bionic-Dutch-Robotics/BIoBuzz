package org.firstinspires.ftc.teamcode.pedro;

import com.qualcomm.robotcore.eventloop.opmode.LinearOpMode;
import com.qualcomm.robotcore.eventloop.opmode.TeleOp;
import com.qualcomm.robotcore.hardware.DcMotor;
import com.qualcomm.robotcore.hardware.DcMotorEx;
import com.qualcomm.robotcore.hardware.DcMotorSimple;
import com.qualcomm.robotcore.util.ElapsedTime;

@TeleOp
public class MecanumTeleOp extends LinearOpMode {
    // Shooter velocity settings
    private double shooterVelocity = 1600;            // Target shooting velocity in ticks/sec
    private final double shooterIdleVelocity = 750;   // Baseline idle velocity (~0.3 power)
    private boolean shooterDebounce = false;

    // Flower ramp servo settings
    private double flowerrampPosition = 0.50;
    private boolean flowerrampDebounce = false;

    // Automated 4-shot state machine
    private enum ShootState {
        IDLE,
        SPOOL_UP,
        OPEN_GATE,
        CLOSE_GATE_PAUSE
    }
    private ShootState shootState = ShootState.IDLE;
    private int shotsCompleted = 0;
    private final ElapsedTime shootTimer = new ElapsedTime();
    private final ElapsedTime speedTimer = new ElapsedTime();
    private final double[] shotVelocities = new double[4];

    // Toggle states and debounces
    private boolean yDebounce = false;

    private boolean transferOn = false;
    private boolean aDebounce = false;

    private boolean intakeOn = false;
    private boolean bDebounce = false;

    @Override
    public void runOpMode() throws InterruptedException {
        // Initialize hardware from Constants
        Constants.create(hardwareMap);

        // Reverse the right side motors
        Constants.front_right.setDirection(DcMotorEx.Direction.REVERSE);
        Constants.back_right.setDirection(DcMotorEx.Direction.REVERSE);

        if (Constants.transfer != null) {
            Constants.transfer.setDirection(DcMotorSimple.Direction.REVERSE);
        }

        // Set ZeroPowerBehavior to BRAKE to stop drifting
        Constants.front_left.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);
        Constants.back_left.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);
        Constants.front_right.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);
        Constants.back_right.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);

        // Master-Slave Outtake configuration: Outtake 1 runs PID Velocity, Outtake 2 follows its power output
        if (Constants.Outtake != null) {
            Constants.Outtake.setDirection(DcMotorEx.Direction.FORWARD);
            Constants.Outtake.setMode(DcMotor.RunMode.RUN_USING_ENCODER);
        }
        if (Constants.Outtake2nd != null) {
            Constants.Outtake2nd.setDirection(DcMotorEx.Direction.FORWARD);
            Constants.Outtake2nd.setMode(DcMotor.RunMode.RUN_WITHOUT_ENCODER);
        }

        // Initialize gate servo position to closed (0.11)
        if (Constants.gate != null) {
            Constants.gate.setPosition(0.11);
        }

        // Initialize adjust servo position
        if (Constants.adjust != null) {
            Constants.adjust.setPosition(0.34);
        }

        // Initialize flowerramp servo position
        if (Constants.flowerramp != null) {
            Constants.flowerramp.setPosition(flowerrampPosition);
        }

        waitForStart();

        if (isStopRequested()) return;

        while (opModeIsActive()) {
            // ================= GAMEPAD 1: All Controls =================
            double y = gamepad1.left_stick_y;
            double x = gamepad1.left_stick_x * 1.1; // Counteract imperfect strafing
            double rx = gamepad1.right_stick_x;

            // Apply deadband to prevent stick drift when joysticks rest slightly off 0
            if (Math.abs(y) < 0.05) y = 0;
            if (Math.abs(x) < 0.05) x = 0;
            if (Math.abs(rx) < 0.05) rx = 0;

            // Denominator is the largest motor power (absolute value) or 1
            double denominator = Math.max(Math.abs(y) + Math.abs(x) + Math.abs(rx), 1);
            double frontLeftPower = (y + x + rx) / denominator;
            double backLeftPower = (y - x + rx) / denominator;
            double frontRightPower = (y - x - rx) / denominator;
            double backRightPower = (y + x - rx) / denominator;

            Constants.front_left.setPower(frontLeftPower);
            Constants.back_left.setPower(backLeftPower);
            Constants.front_right.setPower(frontRightPower);
            Constants.back_right.setPower(backRightPower);

            // Toggle Intake motor on/off with Gamepad 1 B button (runs at 0.75 speed)
            if (gamepad1.b && !bDebounce) {
                intakeOn = !intakeOn;
                bDebounce = true;
            } else if (!gamepad1.b) {
                bDebounce = false;
            }

            if (Constants.Intake != null) {
                if (intakeOn) {
                    Constants.Intake.setPower(0.75);
                } else {
                    Constants.Intake.setPower(0);
                }
            }

            // Shooter Button (gamepad1.y) triggers 4-shot automated sequence
            if (gamepad1.y && !yDebounce && shootState == ShootState.IDLE) {
                shotsCompleted = 0;
                speedTimer.reset();
                shootState = ShootState.SPOOL_UP;
                yDebounce = true;
            } else if (!gamepad1.y) {
                yDebounce = false;
            }

            // Automated Shooter & Gate State Machine (4 shots sequence)
            switch (shootState) {
                case IDLE:
                    // Master Outtake motor runs baseline idle velocity (~0.3 speed)
                    if (Constants.Outtake != null) Constants.Outtake.setVelocity(shooterIdleVelocity);

                    // Gate defaults to closed position (0.11), or manual open (0.22) if holding right_bumper on gamepad1
                    if (Constants.gate != null) {
                        if (gamepad1.right_bumper) {
                            Constants.gate.setPosition(0.22); // manual open
                        } else {
                            Constants.gate.setPosition(0.11); // closed
                        }
                    }
                    break;

                case SPOOL_UP:
                    // Spool up Master Outtake motor to target shooting velocity (1600 TPS)
                    if (Constants.Outtake != null) Constants.Outtake.setVelocity(shooterVelocity);

                    // Gate stays closed while spooling up
                    if (Constants.gate != null) {
                        Constants.gate.setPosition(0.11);
                    }

                    // Check if current velocity has reached target velocity within +/- 5 TPS tolerance
                    double currentVel = (Constants.Outtake != null) ? Constants.Outtake.getVelocity() : 0.0;
                    boolean inTolerance = Math.abs(currentVel - shooterVelocity) <= 5;

                    // Guaranteed minimum 0.1s spool time AND speed within tolerance before opening gate
                    if (inTolerance) {
                        if (speedTimer.seconds() >= 0.1) {
                            if (shotsCompleted >= 0 && shotsCompleted < 4) {
                                shotVelocities[shotsCompleted] = currentVel;
                            }
                            shootTimer.reset();
                            shootState = ShootState.OPEN_GATE;
                        }
                    } else {
                        // Velocity out of tolerance, reset 0.1s timer
                        speedTimer.reset();
                    }
                    break;

                case OPEN_GATE:
                    // Master Outtake continues running at target shooting velocity
                    if (Constants.Outtake != null) Constants.Outtake.setVelocity(shooterVelocity);

                    // Open gate to position 0.22
                    if (Constants.gate != null) {
                        Constants.gate.setPosition(0.22);
                    }

                    // Hold gate open for shot duration (0.15s), then close gate and count shot
                    if (shootTimer.seconds() >= 0.15) {
                        shotsCompleted++;
                        if (Constants.gate != null) {
                            Constants.gate.setPosition(0.11); // close gate
                        }
                        shootTimer.reset();

                        if (shotsCompleted < 4) {
                            shootState = ShootState.CLOSE_GATE_PAUSE;
                        } else {
                            shootState = ShootState.IDLE; // finished 4 shots, return to baseline idle
                        }
                    }
                    break;

                case CLOSE_GATE_PAUSE:
                    // Keep Master Outtake running at target shooting velocity during pause
                    if (Constants.Outtake != null) Constants.Outtake.setVelocity(shooterVelocity);

                    // Gate remains closed to let next element feed into place
                    if (Constants.gate != null) {
                        Constants.gate.setPosition(0.11);
                    }

                    // Pause for consistent duration (0.25s) between shots, then reset speedTimer and verify speed
                    if (shootTimer.seconds() >= 0.25) {
                        speedTimer.reset();
                        shootState = ShootState.SPOOL_UP;
                    }
                    break;
            }

            // Slave Outtake 2nd motor follows Master Outtake motor PID power output
            if (Constants.Outtake2nd != null && Constants.Outtake != null) {
                Constants.Outtake2nd.setPower(Constants.Outtake.getPower());
            }

            // Toggle Transfer motor on/off with Gamepad 1 A button press
            if (gamepad1.a && !aDebounce) {
                transferOn = !transferOn;
                aDebounce = true;
            } else if (!gamepad1.a) {
                aDebounce = false;
            }

            if (Constants.transfer != null) {
                if (transferOn) {
                    Constants.transfer.setPower(1.0);
                } else {
                    Constants.transfer.setPower(0);
                }
            }

            // Servo adjust control (Gamepad 1 Dpad Left)
            if (Constants.adjust != null && gamepad1.dpad_left) {
                Constants.adjust.setPosition(0.34);
            }

            // Fine adjustments for flowerramp servo using Gamepad 1 dpad_up and dpad_down
            if (gamepad1.dpad_up && !flowerrampDebounce) {
                flowerrampPosition = Math.min(1.0, flowerrampPosition + 0.02);
                flowerrampDebounce = true;
            } else if (gamepad1.dpad_down && !flowerrampDebounce) {
                flowerrampPosition = Math.max(0.0, flowerrampPosition - 0.02);
                flowerrampDebounce = true;
            } else if (!gamepad1.dpad_up && !gamepad1.dpad_down) {
                flowerrampDebounce = false;
            }

            if (Constants.flowerramp != null) {
                Constants.flowerramp.setPosition(flowerrampPosition);
            }

            // Telemetry updates
            telemetry.addData("Shoot Sequence State", shootState);
            telemetry.addData("Shots Progress", shootState == ShootState.IDLE ? "IDLE" : (shotsCompleted + " / 4"));
            telemetry.addData("Shot 1 Verified Vel", shotVelocities[0]);
            telemetry.addData("Shot 2 Verified Vel", shotVelocities[1]);
            telemetry.addData("Shot 3 Verified Vel", shotVelocities[2]);
            telemetry.addData("Shot 4 Verified Vel", shotVelocities[3]);
            telemetry.addData("Transfer", transferOn ? "ON" : "OFF");
            telemetry.addData("Intake", intakeOn ? "ON" : "OFF");
            telemetry.addData("Target Shooting Velocity", shooterVelocity);
            if (Constants.Outtake != null) {
                telemetry.addData("Outtake 1 Velocity (Master)", Constants.Outtake.getVelocity());
                telemetry.addData("Master Power Output", Constants.Outtake.getPower());
            }
            if (Constants.Outtake2nd != null) {
                telemetry.addData("Outtake 2 Velocity (Slave)", Constants.Outtake2nd.getVelocity());
            }
            if (Constants.adjust != null) {
                telemetry.addData("adjust position", Constants.adjust.getPosition());
            }
            if (Constants.gate != null) {
                telemetry.addData("Gate Position", Constants.gate.getPosition());
            }
            if (Constants.flowerramp != null) {
                telemetry.addData("Flower Ramp Position", Constants.flowerramp.getPosition());
            }
            telemetry.update();
        }
    }
}
