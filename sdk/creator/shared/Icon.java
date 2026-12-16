import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Keep the same central 720px square in the launcher icon on both hosts. */
class Icon {
    public static void main(String[] args) throws Exception {
        BufferedImage source=ImageIO.read(new File(args[0]));
        if(source==null)throw new IllegalArgumentException("Cannot decode JPEG");
        int x=(source.getWidth()-720)/2,y=(source.getHeight()-720)/2;
        BufferedImage icon=new BufferedImage(192,192,BufferedImage.TYPE_INT_RGB);
        Graphics2D g=icon.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.drawImage(source,0,0,192,192,x,y,x+720,y+720,null);
        g.dispose();
        ImageIO.write(icon,"png",new File(args[1]));
    }
}
