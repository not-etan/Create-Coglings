import java.io.IOException;
/** The first look; its shape and sheets live in tools/ArtGen.java. */
public class Original extends LookKit {
    void shape() { ArtGen.shape(); }
    void draw() { ArtGen.Img[] s = ArtGen.entity(); skin = s[0]; paint = s[1]; glow = s[2]; }
    public static void main(String[] a) throws IOException { new Original().run("original"); }
}
