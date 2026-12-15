/*package org.firstinspires.ftc.teamcode.pedro;
import com.qualcomm.robotcore.eventloop.opmode.LinearOpMode;
import com.qualcomm.robotcore.eventloop.opmode.TeleOp;
import com.qualcomm.robotcore.hardware.DcMotor;
import com.qualcomm.robotcore.hardware.Servo;

@TeleOp(name = "CalebTestBed2 (Blocks to Java)")
public class CalebTestBed2 extends LinearOpMode {

    private DcMotor Transfer;
    private DcMotor Outtake;
    private Servo gate;


    @Override
    public void runOpMode() {
        double POS;
        boolean debounce2;
        boolean debounce;
        double speed;

        Transfer = hardwareMap.get(DcMotor.class, "Transfer");
        Outtake = hardwareMap.get(DcMotor.class, "Outtake");
        gate = hardwareMap.get(Servo.class, "gate");

        // Put initialization blocks here.
        POS = 0.5;
        debounce2 = true;
        debounce = true;
        waitForStart();
        if (opModeIsActive()) {
            // Put run blocks here.
            while (opModeIsActive()) {
                // Put loop blocks here.
                if (gamepad1.a && debounce) {
                    speed += 0.05;
                    debounce = false;
                } else if (gamepad1.b && debounce) {
                    speed += -0.05;
                    debounce = false;
                } else if (!gamepad1.a && !gamepad1.b) {
                    speed += 0;
                    debounce = true;
                } else {
                    speed += 0;
                }
                if (gamepad1.x && debounce2) {
                    POS += -0.01;
                    debounce2 = false;
                } else if (gamepad1.y && debounce2) {
                    POS += 0.01;
                    debounce2 = false;
                } else if (!gamepad1.x && !gamepad1.y) {
                    debounce2 = true;
                    POS += 0;
                } else {
                    POS += 0;
                }
                if (gamepad1.right_bumper) {
                    Transfer.setPower(0.5);
                } else {
                    Transfer.setPower(0);
                }
                if (gamepad1.left_bumper) {
                    Outtake.setPower(speed);
                } else {
                    Outtake.setPower(0);
                }
                gate.setPosition(POS);
                telemetry.addData("Speed", speed);
                telemetry.addData("Servo", POS);
                telemetry.update();
            }
        }
    }
}*/

