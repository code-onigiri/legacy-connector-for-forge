package legacyconnector.v1_12_2.paulscode.sound;

/** Where the listener is and where it looks (the library keeps it in step with the camera). */
public class ListenerData {
    public Vector3D position;
    public Vector3D lookAt;
    public Vector3D up;
    public Vector3D velocity;
    public float angle;

    public ListenerData() {
        this(0, 0, 0, 0, 0, -1, 0, 1, 0, 0);
    }

    public ListenerData(float pX, float pY, float pZ, float lX, float lY, float lZ, float uX, float uY, float uZ, float a) {
        position = new Vector3D(pX, pY, pZ);
        lookAt = new Vector3D(lX, lY, lZ);
        up = new Vector3D(uX, uY, uZ);
        velocity = new Vector3D();
        angle = a;
    }

    public ListenerData(Vector3D p, Vector3D l, Vector3D u, float a) {
        position = p.clone();
        lookAt = l.clone();
        up = u.clone();
        velocity = new Vector3D();
        angle = a;
    }

    public void setData(float pX, float pY, float pZ, float lX, float lY, float lZ, float uX, float uY, float uZ, float a) {
        setPosition(pX, pY, pZ);
        setOrientation(lX, lY, lZ, uX, uY, uZ);
        angle = a;
    }

    public void setData(Vector3D p, Vector3D l, Vector3D u, float a) {
        position = p.clone();
        lookAt = l.clone();
        up = u.clone();
        angle = a;
    }

    public void setData(ListenerData l) {
        if (l == null) return;
        position = l.position.clone();
        lookAt = l.lookAt.clone();
        up = l.up.clone();
        velocity = l.velocity.clone();
        angle = l.angle;
    }

    public void setPosition(float x, float y, float z) {
        position.x = x;
        position.y = y;
        position.z = z;
    }

    public void setPosition(Vector3D p) {
        position = p.clone();
    }

    public void setOrientation(float lX, float lY, float lZ, float uX, float uY, float uZ) {
        lookAt.x = lX;
        lookAt.y = lY;
        lookAt.z = lZ;
        up.x = uX;
        up.y = uY;
        up.z = uZ;
    }

    public void setOrientation(Vector3D l, Vector3D u) {
        lookAt = l.clone();
        up = u.clone();
    }

    public void setVelocity(Vector3D v) {
        velocity = v.clone();
    }

    public void setVelocity(float x, float y, float z) {
        velocity.x = x;
        velocity.y = y;
        velocity.z = z;
    }

    public void setAngle(float a) {
        angle = a;
        lookAt.x = -1.0F * (float) Math.sin(angle);
        lookAt.z = -1.0F * (float) Math.cos(angle);
    }
}
