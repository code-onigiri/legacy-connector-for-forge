package legacyconnector.v1_12_2.paulscode.sound;

/** paulscode's three-component vector (source and listener positions, directions, velocities). */
public class Vector3D {
    public float x;
    public float y;
    public float z;

    public Vector3D() {
    }

    public Vector3D(float x, float y, float z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    @Override
    public Vector3D clone() {
        return new Vector3D(x, y, z);
    }

    public Vector3D cross(Vector3D a, Vector3D b) {
        return new Vector3D(a.y * b.z - b.y * a.z, a.z * b.x - b.z * a.x, a.x * b.y - b.x * a.y);
    }

    public Vector3D cross(Vector3D b) {
        return cross(this, b);
    }

    public float dot(Vector3D a, Vector3D b) {
        return a.x * b.x + a.y * b.y + a.z * b.z;
    }

    public float dot(Vector3D b) {
        return dot(this, b);
    }

    public Vector3D add(Vector3D a, Vector3D b) {
        return new Vector3D(a.x + b.x, a.y + b.y, a.z + b.z);
    }

    public Vector3D add(Vector3D b) {
        return add(this, b);
    }

    public Vector3D subtract(Vector3D a, Vector3D b) {
        return new Vector3D(a.x - b.x, a.y - b.y, a.z - b.z);
    }

    public Vector3D subtract(Vector3D b) {
        return subtract(this, b);
    }

    public float length() {
        return (float) Math.sqrt(x * x + y * y + z * z);
    }

    public void normalize() {
        double len = Math.sqrt(x * x + y * y + z * z);
        if (len == 0.0D) return;
        x = (float) (x / len);
        y = (float) (y / len);
        z = (float) (z / len);
    }

    @Override
    public String toString() {
        return "Vector3D (" + x + ", " + y + ", " + z + ")";
    }
}
