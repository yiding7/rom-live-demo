import com.android.tools.smali.dexlib2.*;
import com.android.tools.smali.dexlib2.iface.ClassDef;
import com.android.tools.smali.dexlib2.writer.io.FileDataStore;
import com.android.tools.smali.dexlib2.writer.pool.DexPool;
import com.android.tools.smali.dexlib2.iface.Method;
import com.android.tools.smali.dexlib2.builder.MutableMethodImplementation;
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction35c;
import com.android.tools.smali.dexlib2.immutable.ImmutableMethod;
import com.android.tools.smali.dexlib2.immutable.ImmutableMethodImplementation;
import com.android.tools.smali.dexlib2.immutable.ImmutableClassDef;
import com.android.tools.smali.dexlib2.immutable.instruction.ImmutableInstruction35c;
import com.android.tools.smali.dexlib2.immutable.instruction.ImmutableInstruction10x;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import com.android.tools.smali.dexlib2.iface.Field;
import com.android.tools.smali.dexlib2.immutable.reference.ImmutableMethodReference;
import com.android.tools.smali.dexlib2.rewriter.*;
import java.io.File;
import java.util.Set;

/** Link the game-specific classes from a hash-verified Creator Kit submission.
 * The complete XEO shell and ROM Motion runtime are compiled separately from this repo.
 */
public final class GameDex {
    private static ClassDef radio(ClassDef activity,String adapter) throws Exception {
        var stub=DexFileFactory.loadDexFile(adapter,Opcodes.forApi(29)).getClasses().stream()
                .filter(c->activity.getType().equals(c.getType())).findFirst().orElseThrow();
        var methods=new ArrayList<Method>();
        if(activity.getType().equals("Lcom/xeo/Session;")){
            var fields=new ArrayList<Field>();
            activity.getFields().forEach(fields::add);
            for(Field f:stub.getFields())if(f.getName().equals("interrupted"))fields.add(f);
            activity.getMethods().forEach(methods::add);
            for(Method m:stub.getMethods())if(m.getName().equals("seedBeat"))methods.add(m);
            return new ImmutableClassDef(activity.getType(),activity.getAccessFlags(),activity.getSuperclass(),
                    activity.getInterfaces(),activity.getSourceFile(),activity.getAnnotations(),fields,methods);
        }
        // Keep the author's menu and callbacks. The adapter delegates ordinary frames unchanged.
        var wrappers=Map.of("onTracking","originalTracking","onFrame","originalFrame","drawLive","originalDrawLive");
        Method menu=null;
        for(Method m:activity.getMethods()){
            String original=wrappers.get(m.getName());
            if(original!=null){
                methods.add(new ImmutableMethod(activity.getType(),original,m.getParameters(),m.getReturnType(),
                        m.getAccessFlags(),m.getAnnotations(),m.getHiddenApiRestrictions(),m.getImplementation()));
            }else methods.add(m);
            if(m.getName().equals("menu") && m.getParameterTypes().isEmpty()
                    && m.getReturnType().equals("V") && AccessFlags.PRIVATE.isSet(m.getAccessFlags()))menu=m;
        }
        for(Method m:stub.getMethods())if(wrappers.containsKey(m.getName()))methods.add(m);
        if(menu==null)throw new IllegalArgumentException("Expected Radio Fit menu()");
        var body=new ImmutableMethodImplementation(1,List.of(
                new ImmutableInstruction35c(Opcode.INVOKE_DIRECT,1,0,0,0,0,0,menu),
                new ImmutableInstruction10x(Opcode.RETURN_VOID)),List.of(),List.of());
        methods.add(new ImmutableMethod(activity.getType(),"returnToMenu",List.of(),"V",
                0,Set.of(),Set.of(),body));
        return new ImmutableClassDef(activity.getType(),activity.getAccessFlags(),activity.getSuperclass(),
                activity.getInterfaces(),activity.getSourceFile(),activity.getAnnotations(),activity.getFields(),methods);
    }
    private static final Set<String> SHARED=Set.of("Arena","Game","GL","Mark","Physics","Shell","CueMixer","GameAudio","Sport","PlayerSeat","GuestRound","PlayerSession","PlayerBadge","PortraitState","FramingView","StanceFrame","PositionGuide","JoinPreview","EyeState","EyeUsb");
    // Offsets in the hash-verified Ink 0.2.0 onPreview. Preserve its guards,
    // Pose.view, preview timestamp and video counter. Replace only drawing,
    // including the old software canvas try/finally. dexlib relocates jumps.
    private static Method preview(Method m) {
        if(!m.getName().equals("onPreview"))return m;
        var code=new MutableMethodImplementation(m.getImplementation());
        var ops=code.getInstructions();
        if(code.getRegisterCount()!=19 || ops.get(ops.size()-1).getLocation().getCodeAddress()!=0xab)
            throw new IllegalArgumentException("Unexpected Ink preview layout");
        for(int i=ops.size()-1;i>=0;i--){
            int at=ops.get(i).getLocation().getCodeAddress();
            if(at==0x32){
                var post=new ImmutableMethodReference("Lcom/xeo/InkMirror;","post",
                        List.of("Landroid/view/SurfaceHolder;","[I","I","I"),"V");
                // holder v10, borrowed pixels v14, width v15, height v7.
                code.replaceInstruction(i,new BuilderInstruction35c(Opcode.INVOKE_STATIC,4,10,14,15,7,0,post));
            }else if((at>=0x23 && at<0x2b) || (at>0x32 && at<0x94) || (at>=0x9d && at<0xab)){
                code.removeInstruction(i);
            }
        }
        return new ImmutableMethod(m.getDefiningClass(),m.getName(),m.getParameters(),m.getReturnType(),
                m.getAccessFlags(),m.getAnnotations(),m.getHiddenApiRestrictions(),
                new ImmutableMethodImplementation(19,code.getInstructions(),List.of(),List.of()));
    }
    private static ClassDef ink(ClassDef activity,String adapter) throws Exception {
        var rewriter=new DexRewriter(new RewriterModule(){
            @Override public Rewriter<Method> getMethodRewriter(Rewriters unused){return GameDex::preview;}
        });
        var methods=new ArrayList<Method>();
        for(Method m:rewriter.getClassDefRewriter().rewrite(activity).getMethods()){
            if(m.getName().equals("back"))throw new IllegalArgumentException("Ink now handles Back");
            methods.add(m);
        }
        var stub=DexFileFactory.loadDexFile(adapter,Opcodes.forApi(29)).getClasses().iterator().next();
        if(!activity.getType().equals(stub.getType()))throw new IllegalArgumentException("Wrong Ink adapter");
        methods.add(java.util.stream.StreamSupport.stream(stub.getMethods().spliterator(),false).filter(m->m.getName().equals("back")).findFirst().orElseThrow());
        return new ImmutableClassDef(activity.getType(),activity.getAccessFlags(),activity.getSuperclass(),
                activity.getInterfaces(),activity.getSourceFile(),activity.getAnnotations(),activity.getFields(),methods);
    }
    public static void main(String[] args) throws Exception {
        var dex=DexFileFactory.loadDexFile(args[0],Opcodes.forApi(29));
        var games=new DexPool(dex.getOpcodes());
        String parent=args[1].equals("SuperMeInkGame")?"Lcom/xeo/Game;":"Lcom/xeo/Sport;";
        boolean entry=false;
        for(ClassDef cls:dex.getClasses()){
            String type=cls.getType();
            if(!type.startsWith("Lcom/xeo/"))continue;
            String base=type.substring("Lcom/xeo/".length(),type.length()-1).split("[$]",2)[0];
            if(SHARED.contains(base) || base.equals("CueMixer-IA"))continue;
            if(type.equals("Lcom/xeo/"+args[1]+";") && parent.equals(cls.getSuperclass()))entry=true;
            if(args[1].equals("RadioFitGame") && (base.equals("RadioFitGame") || base.equals("Session"))
                    && !type.contains("$"))cls=radio(cls,args[3]);
            games.internClass(type.equals("Lcom/xeo/SuperMeInkGame;")?ink(cls,args[3]):cls);
        }
        if(!entry)throw new IllegalArgumentException("Expected a Creator Kit activity extending "+parent);
        var target=new FileDataStore(new File(args[2]));
        try{games.writeTo(target);}finally{target.close();}
    }
}
