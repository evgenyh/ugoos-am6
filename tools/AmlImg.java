import java.io.*;import java.nio.*;import java.nio.charset.StandardCharsets;import java.nio.file.*;
/** Amlogic USB Burning Tool image (v2): "ls IMG" lists items, "x IMG OUTDIR" extracts them, "unsparse IN OUT" expands Android sparse images. */
public class AmlImg{
 static ByteBuffer le(byte[] b){return ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN);}
 static byte[] rd(RandomAccessFile f,long o,int n)throws IOException{byte[] b=new byte[n];f.seek(o);f.readFully(b);return b;}
 static String str(byte[] b,int o,int n){int e=o;while(e<o+n&&b[e]!=0)e++;return new String(b,o,e-o,StandardCharsets.US_ASCII);}
 static void copy(RandomAccessFile f,long o,long n,RandomAccessFile w)throws IOException{byte[] b=new byte[1<<20];f.seek(o);while(n>0){int k=f.read(b,0,(int)Math.min(n,b.length));if(k<0)throw new EOFException();w.write(b,0,k);n-=k;}}
 public static void main(String[] a)throws Exception{try(var f=new RandomAccessFile(a[1],"r")){
  if(a[0].equals("unsparse")){var h=le(rd(f,0,28));if(h.getInt(0)!=0xed26ff3a)throw new IOException("not sparse");int fh=h.getShort(8),ch=h.getShort(10),bs=h.getInt(12),tot=h.getInt(16),nc=h.getInt(20);long p=fh,o=0;
   try(var w=new RandomAccessFile(a[2],"rw")){w.setLength(0);for(int i=0;i<nc;i++){var c=le(rd(f,p,12));int t=c.getShort(0)&0xffff;long blk=c.getInt(4)&0xffffffffL,sz=c.getInt(8)&0xffffffffL,len=blk*bs;w.seek(o);
     if(t==0xCAC1)copy(f,p+ch,len,w);else if(t==0xCAC2){byte[] v=rd(f,p+ch,4);if((v[0]|v[1]|v[2]|v[3])!=0){byte[] b=new byte[bs];for(int k=0;k<bs;k++)b[k]=v[k&3];for(long k=0;k<blk;k++)w.write(b);}}
     if(t!=0xCAC4)o+=len;p+=sz;}w.setLength((tot&0xffffffffL)*bs);}return;}
  var h=le(rd(f,0,64));if(h.getInt(8)!=0x27b51956)throw new IOException("not an Amlogic image");int v=h.getInt(4),n=h.getInt(24),L=v==1?32:256,rec=v==1?128:576;System.out.println("version "+v+" items "+n);
  Path out=a.length>2?Path.of(a[2]).toAbsolutePath().normalize():null;if(out!=null)Files.createDirectories(out);
  for(int i=0;i<n;i++){byte[] r=rd(f,64+(long)i*rec,rec);var b=le(r);long off=b.getLong(16),sz=b.getLong(24);String m=str(r,32,L),s=str(r,32+L,L);byte[] g=rd(f,off,(int)Math.min(4,sz));boolean sp=g.length==4&&le(g).getInt(0)==0xed26ff3a;
   System.out.printf("%-12s %-22s %12d%s%n",m,s,sz,sp?" sparse":"");
   if(a[0].equals("x")){Path t=out.resolve((s+"."+m).replaceAll("[^A-Za-z0-9._-]","_")).normalize();if(!t.startsWith(out))throw new IOException("path");try(var w=new RandomAccessFile(t.toFile(),"rw")){w.setLength(0);copy(f,off,sz,w);}}}}}}
