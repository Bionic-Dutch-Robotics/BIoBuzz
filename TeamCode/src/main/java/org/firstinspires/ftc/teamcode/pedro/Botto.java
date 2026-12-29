package org.firstinspires.ftc.teamcode.pedro;

import com.qualcomm.robotcore.eventloop.opmode.LinearOpMode;
import com.qualcomm.robotcore.eventloop.opmode.TeleOp;
import com.qualcomm.robotcore.hardware.DcMotor;
import com.qualcomm.robotcore.hardware.DcMotorEx;
import com.qualcomm.robotcore.hardware.DcMotorSimple;

@TeleOp(name = "Botto")
public class Botto extends LinearOpMode {
    // Gate testing servo position
    private double gatePosition = 0.11;
    private boolean gateDebounce = false;

    // Gate 2nd testing servo position
    private double gate2ndPostion = 0.11;
    private boolean gate2ndDebounce = false;

    // Adjust testing servo position
    private double adjustPosition = 0.30;
    private boolean adjustDebounce = false;

    // Outtake toggle
    private boolean outtakeOn = false;
    private boolean yDebounce = false;

    // Toggles and debounces
    private boolean transferOn = false;
    private boolean aDebounce = false;

    private boolean intakeOn = false;
    private boolean bDebounce = false;

    @Override
    public void runOpMode() throws InterruptedException {
        // Initialize hardware from Constants
        Constants.create(hardwareMap);

        // Reverse right side motors
        Constants.front_right.setDirection(DcMotorEx.Direction.REVERSE);
        Constants.back_right.setDirection(DcMotorEx.Direction.REVERSE);

        if (Constants.transfer != null) {
            Constants.transfer.setDirection(DcMotorSimple.Direction.REVERSE);
        }

        // Set ZeroPowerBehavior to BRAKE
        Constants.front_left.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);
        Constants.back_left.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);
        Constants.front_right.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);
        Constants.back_right.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);

        // Configure Outtake motors for direct power control
        if (Constants.Outtake != null) {
            Constants.Outtake.setDirection(DcMotorEx.Direction.REVERSE);
            Constants.Outtake.setMode(DcMotor.RunMode.RUN_WITHOUT_ENCODER);
        }
        if (Constants.Outtake2nd != null) {
            Constants.Outtake2nd.setDirection(DcMotorEx.Direction.REVERSE);
            Constants.Outtake2nd.setMode(DcMotor.RunMode.RUN_WITHOUT_ENCODER);
        }

        // Initial servo positions
        if (Constants.gate != null) {
            Constants.gate.setPosition(gatePosition);
        }
        if (Constants.gate2nd != null) {
            Constants.gate2nd.setPosition(gate2ndPostion);
        }
        if (Constants.adjust != null) {
            Constants.adjust.setPosition(adjustPosition);
        }

        waitForStart();

        if (isStopRequested()) return;

        while (opModeIsActive()) {
            // ================= GAMEPAD 1: Drive, Intake & Controls =================
            double y = gamepad1.left_stick_y;
            double x = gamepad1.left_stick_x * 1.1; // Counteract imperfect strafing
            double rx = gamepad1.right_stick_x;

            if (Math.abs(y) < 0.05) y = 0;
            if (Math.abs(x) < 0.05) x = 0;
            if (Math.abs(rx) < 0.05) rx = 0;

            double denominator = Math.max(Math.abs(y) + Math.abs(x) + Math.abs(rx), 1);
            Constants.front_left.setPower((y + x + rx) / denominator);
            Constants.back_left.setPower((y - x + rx) / denominator);
            Constants.front_right.setPower((y - x - rx) / denominator);
            Constants.back_right.setPower((y + x - rx) / denominator);

            // Intake toggle (Gamepad 1 B)
            if (gamepad1.b && !bDebounce) {
                intakeOn = !intakeOn;
                bDebounce = true;
            } else if (!gamepad1.b) {
                bDebounce = false;
            }

            if (Constants.Intake != null) {
                Constants.Intake.setPower(intakeOn ? 0.75 : 0);
            }

            // Outtake motor toggle at half speed (0.5 power on Gamepad 1 Y)
            if (gamepad1.y && !yDebounce) {
                outtakeOn = !outtakeOn;
                yDebounce = true;
            } else if (!gamepad1.y) {
                yDebounce = false;
            }

            if (outtakeOn) {
                if (Constants.Outtake != null) Constants.Outtake.setPower(0.5);
                if (Constants.Outtake2nd != null) Constants.Outtake2nd.setPower(0.5);
            } else {
                if (Constants.Outtake != null) Constants.Outtake.setPower(0);
                if (Constants.Outtake2nd != null) Constants.Outtake2nd.setPower(0);
            }

            // Transfer toggle (Gamepad 1 A)
            if (gamepad1.a && !aDebounce) {
                transferOn = !transferOn;
                aDebounce = true;
            } else if (!gamepad1.a) {
                aDebounce = false;
            }

            if (Constants.transfer != null) {
                Constants.transfer.setPower(transferOn ? 1.0 : 0);
            }

            // ================= ADJUST SERVO FINE-TUNING =================
            // Gamepad 1 Dpad Right / Left fine tunes adjust servo position by +/- 0.01
            if (gamepad1.dpad_right && !adjustDebounce) {
                adjustPosition = Math.min(1.0, adjustPosition + 0.01);
                adjustDebounce = true;
            } else if (gamepad1.dpad_left && !adjustDebounce) {
                adjustPosition = Math.max(0.0, adjustPosition - 0.01);
                adjustDebounce = true;
            } else if (!gamepad1.dpad_right && !gamepad1.dpad_left) {
                adjustDebounce = false;
            }

            if (Constants.adjust != null) {
                Constants.adjust.setPosition(adjustPosition);
            }

            // ================= GATE SERVO FINE-TUNING =================
            // Gamepad 1 Dpad Up / Down fine tunes gate & gate2nd position by +/- 0.01
            if (gamepad1.dpad_up && !gate2ndDebounce) {
                gatePosition = Math.min(1.0, gatePosition + 0.01);
                gate2ndPostion = Math.min(1.0, gate2ndPostion + 0.01);
                gate2ndDebounce = true;
            } else if (gamepad1.dpad_down && !gate2ndDebounce) {
                gatePosition = Math.max(0.0, gatePosition - 0.01);
                gate2ndPostion = Math.max(0.0, gate2ndPostion - 0.01);
                gate2ndDebounce = true;
            } else if (!gamepad1.dpad_down && !gamepad1.dpad_up) {
                gate2ndDebounce = false;
            }

            // Set Gate Servo position (Right Bumper holds manual open 0.22, else fine-tuned position)
            if (Constants.gate != null) {
                if (gamepad1.right_bumper) {
                    Constants.gate.setPosition(0.22); // manual open
                } else {
                    Constants.gate.setPosition(gatePosition);
                }
            }

            if (Constants.gate2nd != null) {
                if (gamepad1.right_bumper) {
                    Constants.gate2nd.setPosition(0.22); // manual open
                } else {
                    Constants.gate2nd.setPosition(gate2ndPostion);
                }
            }

            // Telemetry updates
            telemetry.addData("GATE TEST POSITION", "%.2f", gatePosition);
            telemetry.addData("GATE 2ND POSITION", "%.2f", gate2ndPostion);
            telemetry.addData("ADJUST TEST POSITION", "%.2f", adjustPosition);
            telemetry.addData("Outtake Status", outtakeOn ? "ON (0.5 Power)" : "OFF");
            telemetry.addData("Transfer", transferOn ? "ON" : "OFF");
            telemetry.addData("Intake", intakeOn ? "ON" : "OFF");
            if (Constants.gate != null) {
                telemetry.addData("Gate Actual Servo Pos", Constants.gate.getPosition());
            }
            if (Constants.gate2nd != null) {
                telemetry.addData("Gate 2nd Actual Servo Pos", Constants.gate2nd.getPosition());
            }
            if (Constants.adjust != null) {
                telemetry.addData("Adjust Actual Servo Pos", Constants.adjust.getPosition());
            }
            telemetry.update();
        }
    }
}
