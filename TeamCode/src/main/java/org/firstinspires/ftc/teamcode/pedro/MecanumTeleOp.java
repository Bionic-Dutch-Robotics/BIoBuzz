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

        // Configure both Outtake motors for velocity control
        if (Constants.Outtake != null) {
            Constants.Outtake.setDirection(DcMotorEx.Direction.REVERSE);
            Constants.Outtake.setMode(DcMotor.RunMode.RUN_USING_ENCODER);
        }
        if (Constants.Outtake2nd != null) {
            Constants.Outtake2nd.setDirection(DcMotorEx.Direction.REVERSE);
            Constants.Outtake2nd.setMode(DcMotor.RunMode.RUN_USING_ENCODER);
        }

        // Initialize gate servo position to closed (0.14)
        if (Constants.gate != null) {
            Constants.gate.setPosition(0.1);
        }

        waitForStart();

        if (isStopRequested()) return;

        while (opModeIsActive()) {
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
                    // Outtake motors run continuously at baseline idle velocity (~0.3 speed)
                    if (Constants.Outtake != null) Constants.Outtake.setVelocity(shooterIdleVelocity);
                    if (Constants.Outtake2nd != null) Constants.Outtake2nd.setVelocity(shooterIdleVelocity);

                    // Gate defaults to closed position (0.14), or manual open (0.20) if holding right_bumper
                    if (Constants.gate != null) {
                        if (gamepad1.right_bumper) {
                            Constants.gate.setPosition(0.15); // manual open
                        } else {
                            Constants.gate.setPosition(.1); // closed
                        }
                    }
                    break;

                case SPOOL_UP:
                    // Spool up Outtake motors to target shooting velocity (1600 TPS)
                    if (Constants.Outtake != null) Constants.Outtake.setVelocity(shooterVelocity);
                    if (Constants.Outtake2nd != null) Constants.Outtake2nd.setVelocity(shooterVelocity);

                    // Gate stays closed while spooling up
                    if (Constants.gate != null) {
                        Constants.gate.setPosition(0.10);
                    }

                    // Check if current velocity has reached target velocity within +/- 10 TPS tolerance
                    double currentVel = (Constants.Outtake != null) ? Constants.Outtake.getVelocity() : 0.0;
                    if (Math.abs(currentVel - shooterVelocity) <= 10) {
                        // Ensure velocity remains stable for at least 0.1 seconds (1/10th of a second)
                        if (speedTimer.seconds() >= 0.1) {
                            shootTimer.reset();
                            shootState = ShootState.OPEN_GATE;
                        }
                    } else {
                        // Reset 0.1s timer if velocity falls out of tolerance
                        speedTimer.reset();
                    }
                    break;

                case OPEN_GATE:
                    // Outtake continues running at target shooting velocity
                    if (Constants.Outtake != null) Constants.Outtake.setVelocity(shooterVelocity);
                    if (Constants.Outtake2nd != null) Constants.Outtake2nd.setVelocity(shooterVelocity);

                    // Open gate to position 0.20
                    if (Constants.gate != null) {
                        Constants.gate.setPosition(.15);
                    }

                    // Capture actual real-time motor velocity reported directly from encoder during the shot
                    if (shotsCompleted >= 0 && shotsCompleted < 4) {
                        if (Constants.Outtake != null) {
                            shotVelocities[shotsCompleted] = Constants.Outtake.getVelocity();
                        }
                    }

                    // Hold gate open for consistent shot duration (0.15s), then close gate and count shot
                    if (shootTimer.seconds() >= 0.15) {
                        shotsCompleted++;
                        if (Constants.gate != null) {
                            Constants.gate.setPosition(.1); // close gate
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
                    // Keep Outtake running at target shooting velocity during pause
                    if (Constants.Outtake != null) Constants.Outtake.setVelocity(shooterVelocity);
                    if (Constants.Outtake2nd != null) Constants.Outtake2nd.setVelocity(shooterVelocity);

                    // Gate remains closed to let next element feed into place
                    if (Constants.gate != null) {
                        Constants.gate.setPosition(.15);
                    }

                    // Pause for consistent duration (0.25s) between shots, then verify speed & open gate for next shot
                    if (shootTimer.seconds() >= 0.25) {
                        speedTimer.reset();
                        shootState = ShootState.SPOOL_UP;
                    }
                    break;
            }

            // Toggle Transfer motor on/off with A button press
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

            // Toggle Intake motor on/off with B button press (runs at 0.75 speed)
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

            // Servo adjust control
            if (Constants.adjust != null && gamepad1.dpad_left) {
                Constants.adjust.setPosition(0.34);
            }
            if (Constants.adjust != null && gamepad1.dpad_right) {
                Constants.adjust.setPosition(0.46);
            }


            // Adjust shooter velocity setting with dpad_up and dpad_down
            if (gamepad1.dpad_up && !shooterDebounce) {
                shooterVelocity = Math.min(2500, shooterVelocity + 50);
                shooterDebounce = true;
            } else if (gamepad1.dpad_down && !shooterDebounce) {
                shooterVelocity = Math.max(0, shooterVelocity - 50);
                shooterDebounce = true;
            } else if (!gamepad1.dpad_up && !gamepad1.dpad_down) {
                shooterDebounce = false;
            }

            // Telemetry updates - reporting actual measured velocity from encoder during each shot
            telemetry.addData("Shoot Sequence State", shootState);
            telemetry.addData("Shots Progress", shootState == ShootState.IDLE ? "IDLE" : (shotsCompleted + " / 4"));
            telemetry.addData("Shot 1 Actual Vel", shotVelocities[0]);
            telemetry.addData("Shot 2 Actual Vel", shotVelocities[1]);
            telemetry.addData("Shot 3 Actual Vel", shotVelocities[2]);
            telemetry.addData("Shot 4 Actual Vel", shotVelocities[3]);
            telemetry.addData("Transfer", transferOn ? "ON" : "OFF");
            telemetry.addData("Intake", intakeOn ? "ON" : "OFF");
            telemetry.addData("Target Shooting Velocity", shooterVelocity);
            if (Constants.Outtake != null) {
                telemetry.addData("Outtake 1 Velocity", Constants.Outtake.getVelocity());
            }
            if (Constants.Outtake2nd != null) {
                telemetry.addData("Outtake 2 Velocity", Constants.Outtake2nd.getVelocity());
            }
            if (Constants.adjust != null) {
                telemetry.addData("adjust position", Constants.adjust.getPosition());
            }
            if (Constants.gate != null) {
                telemetry.addData("Gate Position", Constants.gate.getPosition());
            }
            telemetry.update();
        }
    }
}
