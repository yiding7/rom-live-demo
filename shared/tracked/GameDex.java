import com.android.tools.smali.dexlib2.*;
import com.android.tools.smali.dexlib2.iface.ClassDef;
import com.android.tools.smali.dexlib2.writer.io.FileDataStore;
import com.android.tools.smali.dexlib2.writer.pool.DexPool;
import java.io.File;
import java.util.Set;

/** Link the game-specific classes from a hash-verified Creator Kit submission.
 * The complete XEO shell and ROM Motion runtime are compiled separately from this repo.
 */
public final class GameDex {
    private static final Set<String> SHARED=Set.of("Arena","Game","GL","Mark","Physics","Shell","CueMixer","GameAudio","Sport","PlayerSeat","GuestRound","PlayerSession","PlayerBadge","PortraitState","FramingView","PositionGuide","JoinPreview","EyeState","EyeUsb");
    public static void main(String[] args) throws Exception {
        var dex=DexFileFactory.loadDexFile(args[0],Opcodes.forApi(29));
        var games=new DexPool(dex.getOpcodes());
        boolean entry=false;
        for(ClassDef cls:dex.getClasses()){
            String type=cls.getType();
            if(!type.startsWith("Lcom/xeo/"))continue;
            String base=type.substring("Lcom/xeo/".length(),type.length()-1).split("[$]",2)[0];
            if(SHARED.contains(base))continue;
            if(type.equals("Lcom/xeo/"+args[1]+";") && "Lcom/xeo/Sport;".equals(cls.getSuperclass()))entry=true;
            games.internClass(cls);
        }
        if(!entry)throw new IllegalArgumentException("Expected a Creator Kit Sport activity");
        var target=new FileDataStore(new File(args[2]));
        try{games.writeTo(target);}finally{target.close();}
    }
}
