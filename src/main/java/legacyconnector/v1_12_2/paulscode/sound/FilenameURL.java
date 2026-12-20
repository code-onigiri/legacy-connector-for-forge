package legacyconnector.v1_12_2.paulscode.sound;

import java.net.URL;

/** A sound file: its identifier and where its data is (a URL, or a resource found from the identifier). */
public class FilenameURL {
    private final String filename;
    private URL url;

    public FilenameURL(URL url, String identifier) {
        this.filename = identifier;
        this.url = url;
    }

    public FilenameURL(String filename) {
        this.filename = filename;
    }

    public String getFilename() {
        return filename;
    }

    /** The URL; a bare filename is looked up as a resource (paulscode's "Sounds/" folder first), or as a URL string. */
    public URL getURL() {
        if (url == null && filename != null) {
            ClassLoader cl = Thread.currentThread().getContextClassLoader();
            if (cl == null) cl = FilenameURL.class.getClassLoader();
            url = cl.getResource(SoundSystemConfig.getSoundFilesPackage() + filename);
            if (url == null) url = cl.getResource(filename);
            if (url == null) {
                try {
                    url = new URL(filename);
                } catch (java.net.MalformedURLException e) {
                    // no such file
                }
            }
        }
        return url;
    }
}
