package org.firstinspires.ftc.teamcode.pedro;

import com.pedropathing.revhub.drivetrains.MecanumConfig;
import com.pedropathing.revhub.localizers.PinpointConfig;
import com.qualcomm.hardware.gobilda.GoBildaPinpointDriver;
import com.qualcomm.robotcore.hardware.DcMotor;
import com.qualcomm.robotcore.hardware.DcMotorEx;
import com.qualcomm.robotcore.hardware.DcMotorSimple;
import com.qualcomm.robotcore.hardware.HardwareMap;
import com.qualcomm.robotcore.hardware.PIDFCoefficients;
import com.qualcomm.robotcore.hardware.Servo;

import org.firstinspires.ftc.robotcore.external.navigation.DistanceUnit;

/**
 * Pedro 3 constants. Structure follows the official Pedro 3 Constants page.
 */
public class Constants {

    public static DcMotorEx front_left;
    public static DcMotorEx front_right;
    public static DcMotorEx back_left;
    public static DcMotorEx back_right;
    public static DcMotorEx Outtake;
    public static DcMotorEx transfer;
    public static DcMotorEx Outtake2nd;
    public static DcMotorEx Intake;
    public static Servo adjust;
    public static Servo gate;
    public static Servo flowerramp;
    public static Servo gate2nd;

    // Tuned PIDF Coefficients for Master Outtake Motor (P=45.0, F=13.0)
    public static PIDFCoefficients shooterPIDF = new PIDFCoefficients(45.0, 0.0, 0.0, 13.0);

    // ---------------- Drivetrain ----------------
    public static MecanumConfig drivetrainConfig = new MecanumConfig(
            c -> {
                c.frontLeftName.set("front_left");
                c.backLeftName.set("back_left");
                c.frontRightName.set("front_right");
                c.backRightName.set("back_right");

                c.frontLeftDirection.set(DcMotorSimple.Direction.FORWARD);
                c.backLeftDirection.set(DcMotorSimple.Direction.FORWARD);
                c.frontRightDirection.set(DcMotorSimple.Direction.REVERSE);
                c.backRightDirection.set(DcMotorSimple.Direction.REVERSE);

                c.manualBrakeMode.set(true);
            }
    );

    // ---------------- Localizer (goBILDA Pinpoint, 4-bar pods) ----------------
    public static PinpointConfig localizerConfig = new PinpointConfig(
            c -> {
                c.name.set("pinpoint");
                c.podType.set(GoBildaPinpointDriver.GoBildaOdometryPods.goBILDA_4_BAR_POD);
                c.xPodOffset.set(-2.786740911375);
                c.yPodOffset.set(-5.86610219605);
                c.xPodDirection.set(GoBildaPinpointDriver.EncoderDirection.FORWARD);
                c.yPodDirection.set(GoBildaPinpointDriver.EncoderDirection.REVERSED);
                c.globalDistanceUnit.set(DistanceUnit.INCH);
                c.offsetUnits.set(DistanceUnit.INCH);
            }
    );

    public static void create(HardwareMap h) {
        front_left = h.get(DcMotorEx.class, "front_left");
        front_right = h.get(DcMotorEx.class, "front_right");
        back_left = h.get(DcMotorEx.class, "back_left");
        back_right = h.get(DcMotorEx.class, "back_right");

        try {
            Outtake = h.get(DcMotorEx.class, "Outtake");
            Outtake.setDirection(DcMotorEx.Direction.REVERSE);
            Outtake.setMode(DcMotor.RunMode.RUN_USING_ENCODER);
            Outtake.setPIDFCoefficients(DcMotor.RunMode.RUN_USING_ENCODER, shooterPIDF);
        } catch (Exception e) {

        }

        try {
            transfer = h.get(DcMotorEx.class, "Transfer");
        } catch (Exception e) {

        }

        try {
            Intake = h.get(DcMotorEx.class, "Intake");
            Intake.setDirection(DcMotorSimple.Direction.REVERSE);
        } catch (Exception e) {

        }

        try {
            Outtake2nd = h.get(DcMotorEx.class, "Outtake2nd");
            Outtake2nd.setDirection(DcMotorEx.Direction.REVERSE);
            Outtake2nd.setMode(DcMotor.RunMode.RUN_WITHOUT_ENCODER);
        } catch (Exception e) {

        }

        try {
            adjust = h.get(Servo.class, "adjust");
        } catch (Exception e) {

        }

        try {
            gate = h.get(Servo.class, "gate");
        } catch (Exception e) {

        }

        try {
            flowerramp = h.get(Servo.class, "flowerramp");
        } catch (Exception e) {

        }

        try {
            gate2nd = h.get(Servo.class, "gate2nd");
        } catch (Exception e) {

        }
    }
}
