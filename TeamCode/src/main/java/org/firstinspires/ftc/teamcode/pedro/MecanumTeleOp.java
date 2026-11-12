package org.firstinspires.ftc.teamcode.pedro;

import com.qualcomm.robotcore.eventloop.opmode.LinearOpMode;
import com.qualcomm.robotcore.eventloop.opmode.TeleOp;
import com.qualcomm.robotcore.hardware.DcMotor;
import com.qualcomm.robotcore.hardware.DcMotorEx;


@TeleOp
public class MecanumTeleOp extends LinearOpMode {
    @Override
    public void runOpMode() throws InterruptedException {
        // Initialize hardware from Constants
        Constants.create(hardwareMap);

        // Reverse the right side motors
        Constants.frmotor.setDirection(DcMotorEx.Direction.REVERSE);
        Constants.brmotor.setDirection(DcMotorEx.Direction.REVERSE);

        // Set ZeroPowerBehavior to BRAKE to stop drifting
        Constants.flmotor.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);
        Constants.blmotor.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);
        Constants.frmotor.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);
        Constants.brmotor.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);

        waitForStart();

        if (isStopRequested()) return;

        while (opModeIsActive()) {
            double y = gamepad1.left_stick_y;
            double x = -gamepad1.left_stick_x * 1.1; // Counteract imperfect strafing
            double rx = -gamepad1.right_stick_x;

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

            Constants.flmotor.setPower(frontLeftPower);
            Constants.blmotor.setPower(backLeftPower);
            Constants.frmotor.setPower(frontRightPower);
            Constants.brmotor.setPower(backRightPower);
        }
    }
}
