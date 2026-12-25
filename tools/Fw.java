import java.io.*;import java.nio.*;import java.nio.file.*;import java.util.*;import java.util.regex.*;
public class Fw{
 static RandomAccessFile f;static int bs,ipg,isz,dsz;static long gdt;static boolean b64;
 static byte[] rd(long o,int n)throws IOException{byte[] b=new byte[n];f.seek(o);f.readFully(b);return b;}
 static ByteBuffer le(byte[] b){return ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN);}
 static void open(String p)throws IOException{f=new RandomAccessFile(p,"r");ByteBuffer s=le(rd(1024,1024));
  if((s.getShort(56)&0xffff)!=0xEF53)throw new IOException("not ext4: "+p);
  bs=1024<<s.getInt(24);ipg=s.getInt(40);isz=s.getShort(88)&0xffff;b64=(s.getInt(96)&0x80)!=0;dsz=b64?s.getShort(254)&0xffff:32;gdt=(s.getInt(20)+1L)*bs;}
 static ByteBuffer inode(long n)throws IOException{long g=(n-1)/ipg,i=(n-1)%ipg;ByteBuffer d=le(rd(gdt+g*dsz,dsz));
  long t=d.getInt(8)&0xffffffffL;if(b64&&dsz>=64)t|=(d.getInt(40)&0xffffffffL)<<32;return le(rd(t*bs+i*isz,isz));}
 static long size(ByteBuffer i){return (i.getInt(4)&0xffffffffL)|((i.getInt(108)&0xffffffffL)<<32);}
 static void ext(ByteBuffer n,int o,TreeMap<Long,long[]> m)throws IOException{if((n.getShort(o)&0xffff)!=0xF30A)throw new IOException("bad extent");
  int c=n.getShort(o+2)&0xffff,dep=n.getShort(o+6)&0xffff;for(int k=0;k<c;k++){int e=o+12+12*k;long l=n.getInt(e)&0xffffffffL;
  if(dep==0){int len=n.getShort(e+4)&0xffff;boolean un=len>32768;if(un)len-=32768;long p=(n.getInt(e+8)&0xffffffffL)|((n.getShort(e+6)&0xffffL)<<32);m.put(l,new long[]{un?-1:p,len});}
  else{long p=(n.getInt(e+4)&0xffffffffL)|((n.getShort(e+8)&0xffffL)<<32);ext(le(rd(p*bs,bs)),0,m);}}}
 static byte[] data(ByteBuffer i)throws IOException{long sz=size(i);if(sz>400000000L)throw new IOException("big");byte[] r=new byte[(int)sz];int fl=i.getInt(32),mode=i.getShort(0)&0xf000;
  if(mode==0xa000&&sz<60){for(int k=0;k<sz;k++)r[k]=i.get(40+k);return r;}
  if((fl&0x80000)==0){if(sz==0)return r;throw new IOException("no extents");}
  TreeMap<Long,long[]> m=new TreeMap<>();ext(i,40,m);for(var e:m.entrySet()){if(e.getValue()[0]<0)continue;long o=e.getKey()*bs;long n=Math.min(e.getValue()[1]*bs,sz-o);if(n>0)System.arraycopy(rd(e.getValue()[0]*bs,(int)n),0,r,(int)o,(int)n);}return r;}
 interface V{void v(String p,ByteBuffer i)throws IOException;}
 static void walk(long n,String p,V v)throws IOException{ByteBuffer i=inode(n);v.v(p,i);if((i.getShort(0)&0xf000)!=0x4000)return;ByteBuffer d=le(data(i));int o=0;
  while(o+8<=d.capacity()){long in=d.getInt(o)&0xffffffffL;int rl=d.getShort(o+4)&0xffff,nl=d.get(o+6)&0xff;if(rl<8)break;
   if(in!=0&&nl>0){String s=new String(d.array(),o+8,nl);if(!s.equals(".")&&!s.equals(".."))walk(in,p+"/"+s,v);}o+=rl;}}
 public static void main(String[] a)throws Exception{switch(a[0]){
  case "sdat":{List<String> l=Files.readAllLines(Path.of(a[1]));byte[] b=new byte[1<<20];try(var in=new BufferedInputStream(new FileInputStream(a[2]),1<<20);var o=new RandomAccessFile(a[3],"rw")){long mx=0;
   for(String s:l){String[] w=s.split(" ");if(w.length<2)continue;String[] r=w[1].split(",");if(!w[0].matches("new|zero|erase"))continue;for(int k=1;k+1<r.length;k+=2){long x=Long.parseLong(r[k])*4096,y=Long.parseLong(r[k+1])*4096;mx=Math.max(mx,y);
    if(w[0].equals("new")){o.seek(x);long left=y-x;while(left>0){int n=in.readNBytes(b,0,(int)Math.min(left,b.length));if(n<=0)throw new EOFException();o.write(b,0,n);left-=n;}}}}if(o.length()<mx)o.setLength(mx);System.out.println(a[3]+" "+mx);}break;}
  case "ls":{open(a[1]);var o=new PrintStream(new BufferedOutputStream(System.out));walk(2,"",(p,i)->{int m=i.getShort(0)&0xffff;String x="";if((m&0xf000)==0xa000)x=" -> "+new String(data(i));o.printf("%06o %10d %s%s\n",m,size(i),p,x);});o.flush();break;}
  case "x":{open(a[1]);Pattern re=Pattern.compile(a[2]);Path out=Path.of(a[3]).toAbsolutePath().normalize();walk(2,"",(p,i)->{if((i.getShort(0)&0xf000)==0x8000&&re.matcher(p).find()){Path t=out.resolve("."+p.replace(':','_')).normalize();if(!t.startsWith(out))throw new IOException("path");Files.createDirectories(t.getParent());Files.write(t,data(i));}});break;}
  case "ent":{byte[] b=Files.readAllBytes(Path.of(a[1]));int st=Integer.parseInt(a[2]);for(int o=0;o<b.length;o+=st){int n=Math.min(st,b.length-o);int[] c=new int[256];for(int k=0;k<n;k++)c[b[o+k]&255]++;double e=0;for(int q:c)if(q>0){double z=(double)q/n;e-=z*Math.log(z)/Math.log(2);}System.out.printf("%x:%.2f ",o,e);}System.out.println();break;}
  case "str":{byte[] b=Files.readAllBytes(Path.of(a[1]));int mn=Integer.parseInt(a[2]);StringBuilder s=new StringBuilder();var o=new PrintStream(new BufferedOutputStream(System.out));for(byte c:b){if(c>=32&&c<127)s.append((char)c);else{if(s.length()>=mn)o.println(s);s.setLength(0);}}if(s.length()>=mn)o.println(s);o.flush();break;}
  case "dtb":{byte[] b=Files.readAllBytes(Path.of(a[1]));int base=a.length>2?Integer.decode(a[2]):0;ByteBuffer d=ByteBuffer.wrap(b,base,b.length-base).slice();int so=d.getInt(8),st=d.getInt(12),p=so;String path="";var o=new PrintStream(new BufferedOutputStream(System.out));
   for(;;){int t=d.getInt(p);p+=4;if(t==1){int q=p;while(d.get(q)!=0)q++;byte[] n=new byte[q-p];d.get(p,n);path=path+(path.equals("/")?"":"/")+new String(n);p=(q+4)&~3;o.println(path+" {");}
    else if(t==2){int k=path.lastIndexOf('/');path=k<=0?"":path.substring(0,k);}else if(t==3){int len=d.getInt(p),no=d.getInt(p+4);p+=8;int q=st+no;StringBuilder s=new StringBuilder();while(d.get(q)!=0)s.append((char)d.get(q++));byte[] v=new byte[len];d.get(p,v);p=(p+len+3)&~3;
     boolean pr=len>1&&v[len-1]==0&&v[0]!=0;for(int k=0;k<len-1&&pr;k++)if(v[k]!=0&&(v[k]<32||v[k]>126))pr=false;String x;if(pr)x="\""+new String(v,0,len-1).replace("\0","\",\"")+"\"";else if(len%4==0&&len>0){StringBuilder h=new StringBuilder("<");for(int k=0;k<Math.min(len,256);k+=4)h.append(String.format("0x%x ",ByteBuffer.wrap(v).getInt(k)));x=h.toString().trim()+">";}else x="len="+len;o.println(path+":"+s+" = "+x);}
    else if(t==9)break;}o.flush();break;}
 }}}
