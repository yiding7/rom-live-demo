import com.android.tools.smali.dexlib2.*;
import com.android.tools.smali.dexlib2.iface.*;
import com.android.tools.smali.dexlib2.iface.instruction.Instruction;
import com.android.tools.smali.dexlib2.iface.instruction.formats.Instruction35c;
import com.android.tools.smali.dexlib2.iface.reference.MethodReference;
import com.android.tools.smali.dexlib2.immutable.*;
import com.android.tools.smali.dexlib2.immutable.instruction.ImmutableInstruction35c;
import com.android.tools.smali.dexlib2.immutable.reference.ImmutableMethodReference;
import com.android.tools.smali.dexlib2.writer.io.FileDataStore;
import com.android.tools.smali.dexlib2.writer.pool.DexPool;
import java.io.File;
import java.util.*;

/** Link the pinned game's callbacks and menu navigation. Keep manual pause intact. */
public final class LinkDuel {
    private static final String MATCH="Lcom/xeo/Match;", RECOVERY="Lcom/xeo/DuelRecovery;";
    private static final String GAME="Lcom/xeo/HalfDuelGame;";
    private static final Map<String,String> sites=new HashMap<>(Map.of(
        "Lcom/xeo/Players;->sample:frames","frames",
        "Lcom/xeo/HalfDuelGame;->tick:step","step",
        GAME+"->pair:pause","stale",
        GAME+"->paint:drawLive","draw"));

    private static Method link(Method method, Set<MethodReference> helpers) {
        var body=method.getImplementation();
        if(body==null)return method;
        List<Instruction> code=new ArrayList<>();
        boolean changed=false;
        for(Instruction op:body.getInstructions()){
            if(op.getOpcode()==Opcode.INVOKE_VIRTUAL){
                var call=(Instruction35c)op;
                var target=(MethodReference)call.getReference();
                String site=method.getDefiningClass()+"->"+method.getName()+":"+target.getName();
                String owner=target.getName().equals("drawLive")?GAME:MATCH;
                if(target.getDefiningClass().equals(owner) && sites.containsKey(site)){
                    var args=new ArrayList<CharSequence>();
                    args.add(owner);
                    args.addAll(target.getParameterTypes());
                    var ref=new ImmutableMethodReference(RECOVERY,sites.remove(site),args,target.getReturnType());
                    if(!helpers.contains(ref))throw new IllegalStateException("Missing "+ref);
                    op=new ImmutableInstruction35c(Opcode.INVOKE_STATIC,call.getRegisterCount(),
                        call.getRegisterC(),call.getRegisterD(),call.getRegisterE(),call.getRegisterF(),call.getRegisterG(),ref);
                    changed=true;
                }
            }
            code.add(op);
        }
        if(!changed)return method;
        return new ImmutableMethod(method.getDefiningClass(),method.getName(),method.getParameters(),
            method.getReturnType(),method.getAccessFlags(),method.getAnnotations(),method.getHiddenApiRestrictions(),
            new ImmutableMethodImplementation(body.getRegisterCount(),code,body.getTryBlocks(),body.getDebugItems()));
    }

    public static void main(String[] args) throws Exception {
        var dex=DexFileFactory.loadDexFile(new File(args[0]),Opcodes.forApi(29));
        var pool=new DexPool(dex.getOpcodes());
        var helpers=new HashSet<MethodReference>();
        Method back=null;
        for(var cls:DexFileFactory.loadDexFile(new File(args[1]),dex.getOpcodes()).getClasses()){
            if(cls.getType().equals(GAME)){
                for(var method:cls.getVirtualMethods())if(method.getName().equals("back"))back=method;
                continue;
            }
            if(cls.getType().equals(RECOVERY)){
                for(var method:cls.getMethods())helpers.add(method);
            }else if(!cls.getType().equals("Lcom/xeo/StanceFrame;")){
                throw new IllegalStateException("Unexpected class "+cls);
            }
            pool.internClass(cls);
        }
        if(back==null)throw new IllegalStateException("Missing Half Duel back override");
        for(ClassDef cls:dex.getClasses()){
            if(cls.getType().equals("Lcom/xeo/Players;") || cls.getType().equals("Lcom/xeo/HalfDuelGame;")){
                var methods=new ArrayList<Method>();
                for(var m:cls.getMethods())methods.add(link(m,helpers));
                if(cls.getType().equals(GAME)){
                    if(!"Lcom/xeo/Game;".equals(cls.getSuperclass()) || methods.contains(back))
                        throw new IllegalStateException("Unexpected Half Duel navigation");
                    methods.add(back);
                }
                // Give only the local renderer access to the match and camera freshness.
                var fields=new ArrayList<Field>();
                for(Field f:cls.getFields()){
                    if(cls.getType().equals(GAME) && (f.getName().equals("match") || f.getName().equals("received")))
                        f=new ImmutableField(GAME,f.getName(),f.getType(),f.getAccessFlags() & ~AccessFlags.PRIVATE.getValue(),
                                f.getInitialValue(),f.getAnnotations(),f.getHiddenApiRestrictions());
                    fields.add(f);
                }
                cls=new ImmutableClassDef(cls.getType(),cls.getAccessFlags(),cls.getSuperclass(),cls.getInterfaces(),
                    cls.getSourceFile(),cls.getAnnotations(),fields,methods);
            }
            pool.internClass(cls);
        }
        if(!sites.isEmpty())throw new IllegalStateException("Missing sites "+sites);
        var out=new FileDataStore(new File(args[2]));
        try{pool.writeTo(out);}finally{out.close();}
    }
}
