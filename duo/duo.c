// Che do 2 nguoi: chay trong tien trinh game, chen vao il2cpp bang cach doi con tro ham trong MethodInfo.
// Chi dung cho libil2cpp.so cua ban 0.60.0 (kiem tra ma o dau tep truoc khi lam gi).
#include <jni.h>
#include <dlfcn.h>
#include <link.h>
#include <stdint.h>
#include <string.h>
#include <stdio.h>
#include <stdlib.h>
#include <stdatomic.h>
#include <pthread.h>
#include <unistd.h>
#include <sys/stat.h>
#include <android/log.h>
#define LOG(...) __android_log_print(ANDROID_LOG_INFO,"PVZDuo",__VA_ARGS__)
#define F(T,o,off) (*(T*)((char*)(o)+(off)))
typedef struct { void *ptr,*vptr,*invoker; } Method;      // phan dau MethodInfo
typedef void (*Fn)(void*,void*);
static uintptr_t base; static void *lib;
static void *cFirst,*cCard,*cShovel;
#define ST(c) F(char*,c,0xb8)                              // vung bien static cua lop
#define GAMESTATE F(int,ST(cFirst),0x44)                   // 0 chon the, 1 chuyen canh, 2 dang danh
#define NOWGEZI   F(int,ST(cFirst),0x48)                   // so the da len khay
#define PLANTING  F(uint8_t,ST(cCard),8)
#define SHOVELING F(uint8_t,ST(cShovel),0)
// Bien cua doi tuong
#define SUN(f) F(int,f,0x108)
#define CARD_MAIN 0x38
#define CARD_STATE 0x88
#define CARD_SLOT 0xa8                                    // xuankage2: o tren khay, dem tu 0
enum { HALF=5, SHOVEL=-2, NOSEL=-1 };

static atomic_int want, on, profile, winner=-1, sel[2]={NOSEL,NOSEL}, ready[2][HALF], twin;   // twin: dang chon the bang hai khung rieng
static int wallet[2], rest, cnt[2], rdy[2], ctx=-1, frame, busy;    // cnt: so the tren khay tung nguoi; ctx: dang chay ma game thay cho ai
static void *first; static void *cards[2][HALF]; static int seen[2][HALF]; static void *shovel;
static char dir[512];

// ---- thu muc luu rieng tung nguoi: game doc lai save.json moi lan dung nen chi can doi duong dan
static void *image,*imgTMP; static void *(*classFrom)(void*,const char*,const char*); static void *(*methodFrom)(void*,const char*,int);
typedef void* (*PathFn)(void); static PathFn realPath; static void *(*newString)(const char*);
static void *path(void){
    if(!atomic_load(&on)||!dir[0]) return realPath();
    char b[600]; snprintf(b,sizeof b,"%s/duo/p%d",dir,atomic_load(&profile)+1); return newString(b);
}

// ---- hang doi thao tac tu luong giao dien
static void enter(int p); static void leave(void); static void views(void);
typedef struct { int p,slot,x,y; } Act;
static Act q[32]; static int qh,qt; static pthread_mutex_t mu=PTHREAD_MUTEX_INITIALIZER;
static int pop(Act *a){ pthread_mutex_lock(&mu); int r=qh!=qt; if(r){ *a=q[qh]; qh=(qh+1)&31; } pthread_mutex_unlock(&mu); return r; }
static void push(Act a){ pthread_mutex_lock(&mu); int n=(qt+1)&31; if(n!=qh){ q[qt]=a; qt=n; } pthread_mutex_unlock(&mu); }

static Fn oFirst,oCard,oCardDown,oShovel,oTileDown;

/** Nang nhan duoc chia doi, le thi don lai. Nang bi tru ngoai luot trong (the dac biet) cung chia doi. */
static void settle(void *f){
    int d=SUN(f)-wallet[0]-wallet[1]-rest;
    if(d){ d+=rest; int h=d/2; wallet[0]+=h; wallet[1]+=h; rest=d-2*h; }
    for(int i=0;i<2;i++){ if(wallet[i]<0){ wallet[1-i]+=wallet[i]; wallet[i]=0; } }
}

static void *tile(void *f,int x,int y){                    // First.gridCache[x,y]
    void *g=F(void*,f,0x28); if(!g||x<0||x>8||y<0||y>4) return 0;
    int64_t *b=F(int64_t*,g,0x10); if(!b||x>=(int)b[0]||y>=(int)b[2]) return 0;
    return F(void*,g,0x20+8*(x*(int)b[2]+y));
}

/** Mot luot trong tron ven: dat nang bang vi nguoi do, cam the, bam o, khong trong duoc thi tra the. */
static void act(void *f,Act a){
    void *t=tile(f,a.x,a.y); if(!t||PLANTING||SHOVELING) return;
    if(a.slot==SHOVEL){
        if(!shovel) return;
        oShovel(shovel,0); if(!SHOVELING) return;
        oTileDown(t,0); if(SHOVELING) oShovel(shovel,0);
        return;
    }
    if(a.slot<0||a.slot>=HALF||!cards[a.p][a.slot]||frame-seen[a.p][a.slot]>3) return;
    void *c=cards[a.p][a.slot]; int all=SUN(f), o=1-a.p;
    SUN(f)=wallet[a.p];
    // Game tru nang va hoi moi the cung loai cay tren khay: tam giau the cua nguoi kia.
    void *hid[HALF]; int nh=0;
    for(int i=0;i<HALF;i++) if(cards[o][i]&&frame-seen[o][i]<=3&&F(int,cards[o][i],CARD_STATE)==1){ hid[nh++]=cards[o][i]; F(int,cards[o][i],CARD_STATE)=5; }
    enter(a.p);
    oCardDown(c,0);
    if(PLANTING){ oTileDown(t,0); if(PLANTING) oCardDown(c,0); }
    leave();
    for(int i=0;i<nh;i++) F(int,hid[i],CARD_STATE)=1;
    int spent=wallet[a.p]-SUN(f); wallet[a.p]-=spent; SUN(f)=all-spent;
    LOG("p%d slot %d o %d,%d tru %d con %d",a.p+1,a.slot,a.x,a.y,spent,wallet[a.p]);
}

static atomic_int show=-1; static int pend, card[2][2], coin0, fight;       // show: dang khoe the cua ai
#define CARDID F(int,ST(cFirst),0x10)
#define RARITY F(int,ST(cFirst),0x18)
#define LASTDECK F(void*,ST(cFirst),0x80)                  // yeCards: khay tran truoc, dung cho nut chon lai the cu

/** Doc so xu trong file luu cua p; add != 0 thi cong vao roi ghi lai. */
static int coins(int p,int add){
    char b[600]; snprintf(b,sizeof b,"%s/duo/p%d/save.json",dir,p+1); FILE *f=fopen(b,"rb"); if(!f) return 0;
    fseek(f,0,SEEK_END); long n=ftell(f); rewind(f); char *t=n>0&&n<1<<24?malloc(n+1):0; if(!t){ fclose(f); return 0; }
    n=fread(t,1,n,f); t[n]=0; fclose(f);
    char *c=strstr(t,"\"coin\":"), *e; int v=0;
    if(c){ c+=7; v=strtol(c,&e,10); if(add&&e>c&&(f=fopen(b,"wb"))){ v+=add; fwrite(t,1,c-t,f); fprintf(f,"%d",v); fwrite(e,1,n-(e-t),f); fclose(f); } }
    free(t); return v;
}
/** Xu nhat trong tran game ghi het vao file nguoi 1: chia doi, le thi nguoi 1 giu. */
static void shareCoins(void){
    if(!fight) return; fight=0; int gain=coins(0,0)-coin0, half=gain/2; if(half<=0) return;
    int was=atomic_load(&profile); Fn hash=(Fn)(base+0x12bd390);                  // GameStart.xieHash
    coins(0,-half); atomic_store(&profile,0); hash(0,0); coins(1,half); atomic_store(&profile,1); hash(0,0); atomic_store(&profile,was);
    LOG("chia %d xu, moi nguoi %d",gain,half);
}
static Fn oFirstStart; static void hFirstStart(void *f,void *m){
    first=0;
    if(atomic_load(&on)){ atomic_store(&profile,0); atomic_store(&show,-1); pend=0; LASTDECK=0; coin0=coins(0,0); fight=1; views(); }
    oFirstStart(f,m);
}   // man moi: doi tuong moi co the trung dia chi cu


// ---- hai goc nhin: khung hinh cao gap doi, camera goc ve nua tren cho nguoi 1, camera thu hai ve nua duoi cho nguoi 2.
// Do cua rieng ai nam o lop (layer) rieng cua nguoi do, camera cua nguoi kia khong thay va cham vao cung khong trung.
typedef struct { float x,y,z; } V3; typedef struct { float x,y,w,h; } Rect;
enum { L0=20 };                                            // lop 20 cua nguoi 1, 21 cua nguoi 2: game khong dung
#define AT(T,a) ((T)(base+(a)))
#define goOf(c)   AT(void*(*)(void*,void*),0x234fee4)(c,0)
#define trOf(g)   AT(void*(*)(void*,void*),0x23531ac)(g,0)
#define layerOf(g) AT(int(*)(void*,void*),0x23531e8)(g,0)
#define parentOf(t) AT(void*(*)(void*,void*),0x235bfd0)(t,0)
#define kids(t)   AT(int(*)(void*,void*),0x235d594)(t,0)
#define kid(t,i)  AT(void*(*)(void*,int,void*),0x235d944)(t,i,0)
#define find(t,n) AT(void*(*)(void*,void*,void*),0x235d6a4)(t,newString(n),0)
#define nameOf(o) AT(void*(*)(void*,void*),0x235683c)(o,0)
#define setName(o,n) AT(void(*)(void*,void*,void*),0x23568ec)(o,n,0)
#define destroy(o) AT(Fn,0x2356fc4)(o,0)
#define getPos(t) AT(V3(*)(void*,void*),0x235b704)(t,0)
#define setPos(t,v) AT(void(*)(void*,V3,void*),0x235b790)(t,v,0)
#define getScale(t) AT(V3(*)(void*,void*),0x235c758)(t,0)
#define setScale(t,v) AT(void(*)(void*,V3,void*),0x235c7f8)(t,v,0)
#define mainCam() AT(void*(*)(void*),0x232595c)(0)
#define setRect(c,r) AT(void(*)(void*,Rect,void*),0x2324f00)(c,r,0)
#define NATIVE(o) F(char*,o,0x10)                          // doi tuong ben engine; 0 = da bi huy
#define alive(o) ((o)&&NATIVE(o))
// Bien cua Camera trong libunity (ban nay khong con ham set): clearFlags, cullingMask, depth, orthographic
#define C_CLEAR(c) F(int,NATIVE(c),0x418)
#define C_MASK(c)  F(uint32_t,NATIVE(c),0x43c)
#define C_DEPTH(c) F(float,NATIVE(c),0x444)
#define C_ORTHO(c) F(uint8_t,NATIVE(c),0x523)

static uint32_t (*pin)(void*,int); static void *(*pinned)(uint32_t); static void (*unpin)(uint32_t);
static void *(*newWide)(const uint16_t*,int); static void *(*typeOf)(void*); static void *(*typeObj)(void*); static void *(*newObj)(void*);
static void *cCamera,*cGO,*cSprite,*cCanvas; static char waitUtf[64];
typedef struct { uint32_t a,b; } Pair;                     // do goc va ban sao, giu bang gchandle
enum { CHOOSER, TRAY, BUTTON, SHOV, NPAIR }; static Pair pairs[NPAIR]; static uint32_t cam1,cam2,sun2,label[2],labelText; static void *start0;
static void *got_(uint32_t h){ return h?pinned(h):0; }
static void put(uint32_t *h,void *o){ if(*h) unpin(*h); *h=o?pin(o,0):0; }
static void *comp(void *go,void *k){ return AT(void*(*)(void*,void*,void*),0x2352db0)(go,typeObj(typeOf(k)),0); }

static void lay(void *t,int layer){
    AT(void(*)(void*,int,void*),0x2353224)(goOf(t),layer,0);
    for(int i=0,n=kids(t);i<n;i++) lay(kid(t,i),layer);
}
static void *second(void *name){                           // hai dau cach + ten: CardClick.Start doi ten o ra so, dau cach dau khong lam hong
    int n=F(int,name,0x10); uint16_t b[128]={' ',' '}; if(n>120) n=120; memcpy(b+2,(char*)name+0x14,n*2); return newWide(b,n+2);
}
static void rename2(void *t){ void *g=goOf(t); setName(g,second(nameOf(g))); for(int i=0,n=kids(t);i<n;i++) rename2(kid(t,i)); }
static void *twinOf(int k,void *go,int rename){
    void *up=parentOf(trOf(go)), *c=up?AT(void*(*)(void*,void*,int,void*),0x2356f24)(go,up,0,0):AT(void*(*)(void*,void*),0x2356d38)(go,0);
    if(rename) rename2(trOf(c));
    lay(trOf(go),L0); lay(trOf(c),L0+1); put(&pairs[k].a,go); put(&pairs[k].b,c); return c;
}
typedef void (*SetFn)(void*,void*,void*); typedef void *(*GetFn)(void*,void*);
static void setText(void *tmp,void *str){ if(alive(tmp)){ void *k=*(void**)tmp; F(SetFn,k,0x558)(tmp,str,F(void*,k,0x560)); } }
static void *getText(void *tmp){ void *k=*(void**)tmp; return F(GetFn,k,0x548)(tmp,F(void*,k,0x550)); }
static int owner(void *component){ int l=layerOf(goOf(component))-L0; return l==0||l==1?l:-1; }

/** Game tim o the, tranh minh hoa... bang ten tren ca canh: khi dang lam thay nguoi 2 thi tim ban cua nguoi 2 truoc. */
typedef void *(*FindFn)(void*); static FindFn realFind,realTag,realTags;
static void *hFind(void *name){ if(ctx==1&&name){ void *o=realFind(second(name)); if(o) return o; } return realFind(name); }
/** Bo the cua nguoi kia khoi danh sach (don mang tai cho roi rut ngan do dai). */
static void *hTags(void *tag){
    void *a=realTags(tag); if(ctx<0||!a) return a;
    int64_t *n=&F(int64_t,a,0x18); void **v=&F(void*,a,0x20); int k=0;
    for(int i=0;i<*n;i++) if(layerOf(v[i])!=L0+1-ctx) v[k++]=v[i];
    *n=k; return a;
}
static void *hTag(void *tag){
    if(ctx<0) return realTag(tag);
    void *a=hTags(tag); if(!a) return 0; int n=(int)F(int64_t,a,0x18); void **v=&F(void*,a,0x20);
    for(int i=0;i<n;i++) if(layerOf(v[i])==L0+ctx) return v[i];
    return n?v[0]:0;
}
static void enter(int p){ ctx=p; atomic_store(&profile,p); NOWGEZI=cnt[p]; }
static void leave(void){ cnt[ctx]=NOWGEZI; NOWGEZI=cnt[0]+cnt[1]; ctx=-1; atomic_store(&profile,0); }

/** Nhan doi khung chon the, khay, nut vao tran. Goi truoc khi khung goc do the vao kho. */
static void makeTwins(void *chooser,void *slot0){
    void *root=goOf(chooser), *panel=parentOf(trOf(slot0)), *tray=goOf(parentOf(panel)), *btn=realFind(newString("SeedChooser_Button"));
    if(!btn) return;
    cnt[0]=cnt[1]=rdy[0]=rdy[1]=0;
    for(int i=HALF;i<kids(panel);i++){ void *r=comp(goOf(kid(panel,i)),cSprite); if(r) AT(void(*)(void*,int,void*),0x2332db4)(r,0,0); }   // moi nguoi 5 o
    void *c=twinOf(CHOOSER,root,1), *cv=comp(c,cCanvas), *k=got_(cam2);
    if(cv&&k) AT(void(*)(void*,void*,void*),0x253a640)(cv,k,0);      // thanh cuon cua nguoi 2 nhan cham qua camera 2
    void *t=twinOf(TRAY,tray,1); (void)t;
    void *b=twinOf(BUTTON,btn,0); void *kb=classFrom(image,"","seedChooseBottom"); start0=comp(btn,kb);
    void *kt=0; for(int i=0;i<2;i++){ void *x=find(trOf(i?b:btn),"Text (TMP)"); if(!x) continue; if(!kt) kt=classFrom(imgTMP,"TMPro","TextMeshPro"); put(&label[i],comp(goOf(x),kt)); }
    void *l=got_(label[0]); if(l) put(&labelText,getText(l));
    atomic_store(&twin,1); LOG("hai khung chon the");
}

static void newCamera(void *m){
    void *g=newObj(cGO); AT(void(*)(void*,void*,void*),0x2353480)(g,newString("Camera nguoi 2"),0);
    AT(void(*)(void*,void*,void*),0x235ca1c)(trOf(g),trOf(goOf(m)),0);                       // con cua camera goc: di theo moi chuyen dong
    void *t=trOf(g); setPos(t,((V3){0,0,0})); setScale(t,((V3){1,1,1}));
    void *c=AT(void*(*)(void*,void*,void*),0x2353168)(g,typeObj(typeOf(cCamera)),0);
    AT(void(*)(void*,float,void*),0x23247b0)(c,AT(float(*)(void*,void*),0x2324774)(m,0),0); AT(void(*)(void*,float,void*),0x2324838)(c,AT(float(*)(void*,void*),0x23247fc)(m,0),0);
    typedef struct { float r,g,b,a; } Col; AT(void(*)(void*,Col,void*),0x2324cd4)(c,AT(Col(*)(void*,void*),0x2324c38)(m,0),0);
    C_CLEAR(c)=C_CLEAR(m); C_DEPTH(c)=C_DEPTH(m)-1; C_ORTHO(c)=C_ORTHO(m); C_MASK(m)&=~(1u<<(L0+1)); C_MASK(c)=(C_MASK(m)|1u<<(L0+1))&~(1u<<L0);
    put(&cam1,m); put(&cam2,c); LOG("camera thu hai, mat na %x %x",C_MASK(m),C_MASK(c));
}
/** Moi khung hinh, moi canh. */
static void views(void){
    void *m=mainCam(); if(!alive(m)) return;
    if(got_(cam1)!=m||!alive(got_(cam2))) newCamera(m);
    void *c=got_(cam2); if(!alive(c)) return;
    setRect(m,((Rect){0,.5f,1,.5f})); setRect(c,((Rect){0,0,1,.5f}));
    AT(void(*)(void*,float,void*),0x23249fc)(c,AT(float(*)(void*,void*),0x23249c0)(m,0),0);  // orthographicSize
    static int n; n++;
    for(int i=0;i<NPAIR;i++){
        void *a=got_(pairs[i].a), *b=got_(pairs[i].b); if(!b) continue;
        if(!alive(a)){ if(alive(b)) destroy(b); put(&pairs[i].a,0); put(&pairs[i].b,0); if(i==CHOOSER) atomic_store(&twin,0); continue; }
        int on1=AT(int(*)(void*,void*),0x23532ac)(a,0)&1, on2=AT(int(*)(void*,void*),0x23532ac)(b,0)&1;
        if(on1!=on2) AT(void(*)(void*,int,void*),0x2353268)(b,on1,0);
        setPos(trOf(b),getPos(trOf(a)));
        if(n%15==i&&i!=SHOV){ lay(trOf(a),L0); lay(trOf(b),L0+1); }                          // game vua sinh them do trong do
    }
    for(int p=0;p<2;p++){                                                                    // xeng dang cam thi to len
        void *g=got_(p?pairs[SHOV].b:pairs[SHOV].a); static V3 base1; if(!alive(g)) continue;
        if(p==0&&base1.x==0) base1=getScale(trOf(g));
        float k=atomic_load(&sel[p])==SHOVEL?1.3f:1; setScale(trOf(g),((V3){base1.x*k,base1.y*k,base1.z}));
    }
}
typedef void (*RenderFn)(void*,void*,void*,void*); static RenderFn oRender;
static void hRender(void *p,void *context,void *list,void *m){ if(atomic_load(&on)) views(); oRender(p,context,list,m); }

// ---- het tran: nguoi 1 rut the va luu, giu canh lai, roi nguoi 2 rut the va luu, xong moi chuyen canh
typedef void *(*LoadFn)(void*,int,void*,int); static LoadFn realLoad; static int hold,held;
static int isReward(void *s){                              // System.String: do dai o 0x10, chu UTF-16 o 0x14
    static const char r[]="Xuanguan 5"; if(!s||F(int,s,0x10)!=10) return 0;
    for(int i=0;i<10;i++) if(F(uint16_t,s,0x14+2*i)!=r[i]) return 0;
    return 1;
}
static int got[2];
static void *loadScene(void *name,int i,void *par,int next){
    if(!atomic_load(&on)) return realLoad(name,i,par,next);
    int who=atomic_load(&winner);
    if(who>=0){ got[who]=isReward(name); card[who][0]=CARDID; card[who][1]=RARITY; }
    if(hold){ held=1; return 0; }
    shareCoins(); LASTDECK=0; int s=-1;
    if(who==1){ if(got[0]){ s=0; pend=got[1]; } else if(got[1]) s=1; }            // khoe the nguoi 1 truoc, nguoi 2 sau
    else if(pend){ s=1; pend=0; }
    atomic_store(&show,s);
    if(s>=0){ CARDID=card[s][0]; RARITY=card[s][1]; name=newString("Xuanguan 5"); LOG("khoe the %d cua nguoi %d",CARDID,s+1); }
    return realLoad(name,i,par,next);
}
typedef int (*StepFn)(void*,void*); static Fn oStepF; static Fn oWin; static void *bag;
static void hWin(void *w,void *m){
    if(atomic_load(&on)&&!F(uint8_t,w,0x40)){ bag=w; atomic_store(&profile,0); atomic_store(&winner,0); LOG("nguoi 1 rut the"); }
    oWin(w,m);
}
static int hStep(void *it,void *m){
    StepFn step=(StepFn)oStepF; int who=atomic_load(&winner);
    if(!atomic_load(&on)||who<0) return step(it,m)&1;
    hold=who==0; held=0; int more=step(it,m)&1; hold=0;
    if(more) return 1;
    if(who==0&&held&&bag){
        shareCoins(); atomic_store(&profile,1); atomic_store(&winner,1); LOG("nguoi 2 rut the");
        F(uint8_t,bag,0x40)=0; oWin(bag,0);
    } else { LOG("xong luot rut the"); atomic_store(&profile,0); atomic_store(&winner,-1); bag=0; }
    return 0;
}

// ---- menu chinh: doi che do o day roi nap lai canh, de moi file luu duoc doc lai tu dau
static Fn oMenu,oMenuStart; static void hMenuStart(void *g,void *m);
static void hMenu(void *g,void *m){
    if(atomic_load(&want)!=atomic_load(&on)){
        atomic_store(&on,atomic_load(&want)); atomic_store(&profile,0); atomic_store(&winner,-1); atomic_store(&show,-1); atomic_store(&twin,0); pend=fight=0; first=0;
        LOG("che do 2 nguoi %d",atomic_load(&on));
        if(atomic_load(&on)) hMenuStart(g,0);                          // tao file luu truoc khi canh moi doc
        ((Fn)(base+0x2363df8))(newString("Zhucaidan"),0); return;      // SceneManager.LoadScene(string)
    }
    oMenu(g,m);
}
#ifdef THU
/** Ban quay phim: chep files/demo<n>.json (n = 0 choi mot minh, 1, 2) de len file luu roi nho game tinh lai ma kiem tra. */
static void demo(int n){
    char b[600]; snprintf(b,sizeof b,"%s/demo%d.json",dir,n); FILE *f=fopen(b,"rb"); if(!f) return;
    static char t[1<<16]; size_t k=fread(t,1,sizeof t,f); fclose(f);
    if(n) snprintf(b,sizeof b,"%s/duo/p%d/save.json",dir,n); else snprintf(b,sizeof b,"%s/save.json",dir);
    if((f=fopen(b,"wb"))){ fwrite(t,1,k,f); fclose(f); ((Fn)(base+0x12bd390))(0,0); LOG("demo %d: %zu",n,k); }
}
#endif
/** Game tu tao file luu con thieu trong ham nay: chay cho nguoi 2 truoc, nguoi 1 sau. */
static void hMenuStart(void *g,void *m){
#ifdef THU
    if(atomic_load(&on)){ atomic_store(&profile,1); demo(2); atomic_store(&profile,0); demo(1); } else demo(0);
#endif
    if(atomic_load(&on)){ atomic_store(&profile,1); oMenuStart(g,m); atomic_store(&profile,0); }
    oMenuStart(g,m);
}

static void hFirst(void *f,void *m){
#ifdef THU
    if(!atomic_load(&on)){ static void *t; if(GAMESTATE==2&&t!=f){ t=f; SUN(f)+=6000; } }
#endif
    if(!atomic_load(&on)){ oFirst(f,m); return; }
    if(f!=first){ first=f; wallet[0]=wallet[1]=rest=0; shovel=0; memset(cards,0,sizeof cards);
        atomic_store(&profile,0); atomic_store(&sel[0],NOSEL); atomic_store(&sel[1],NOSEL); qh=qt=0; }
#ifdef THU
    { static void *t; if(GAMESTATE==2&&t!=f){ t=f; SUN(f)+=6000; } }           // chi ban thu: tools/duo.py voi PVZ_THU=1
#endif
    frame++; oFirst(f,m); settle(f);
    if(GAMESTATE==2&&busy<=0){ Act a; if(pop(&a)){ act(f,a); settle(f); busy=2; } }   // Destroy tre het khung hinh, nen cach nhau
    else if(busy>0) busy--;
    void *t=F(void*,f,0x110), *t2=got_(sun2);                                 // First.SunText: moi khay hien nang cua chu khay
    if(alive(t)&&got_(pairs[TRAY].b)){
        if(!alive(t2)){ void *x=find(trOf(got_(pairs[TRAY].b)),"  SunNumber"); if(x){ t2=comp(goOf(x),*(void**)t); put(&sun2,t2); } }
        char b[16]; for(int i=0;i<2;i++){ snprintf(b,sizeof b,"%d",wallet[i]); setText(i?t2:t,newString(b)); }
    }
    if(GAMESTATE==2&&!got_(pairs[SHOV].b)){                                   // chi sao cai hinh, bo phan dieu khien
        void *g=realFind(newString("Shovel_hi_res")); if(g){ void *b=twinOf(SHOV,g,0), *k=comp(b,classFrom(image,"","Shovel")); if(k) destroy(k); }
    }
}

/** The to mau theo First.Sun: cho no thay vi cua chu the. The dang chon thi to len. */
static void hCard(void *c,void *m){
    void *f=F(void*,c,CARD_MAIN); int s=F(int,c,CARD_SLOT), o;
    if(!atomic_load(&on)||!f||f!=first||F(int,c,CARD_STATE)!=1||s<0||s>=HALF||(o=owner(c))<0){ oCard(c,m); return; }
    static V3 size[2][HALF]; static uint8_t big[2][HALF];
    if(cards[o][s]!=c) big[o][s]=0;
    cards[o][s]=c; seen[o][s]=frame;
    if(GAMESTATE!=2){ oCard(c,m); return; }
    int all=SUN(f), w=wallet[o]; void *pro=F(void*,c,0x28);                   // Cardproperties: cost 0x24, nowcoolDown 0x2c
    atomic_store(&ready[o][s],pro&&F(int,pro,0x24)<=w&&F(float,pro,0x2c)<=0); SUN(f)=w; oCard(c,m); SUN(f)=all+SUN(f)-w;
    int up=atomic_load(&sel[o])==s; void *t=trOf(goOf(c));
    if(up&&!big[o][s]) size[o][s]=getScale(t);
    if(up) setScale(t,((V3){size[o][s].x*1.25f,size[o][s].y*1.25f,size[o][s].z})); else if(big[o][s]) setScale(t,size[o][s]);
    big[o][s]=up;
}

static void showReady(int p){ void *l=got_(label[p]); if(alive(l)) setText(l,rdy[p]?newString(waitUtf):got_(labelText)); }
static void hCardDown(void *c,void *m){
    int o; if(!atomic_load(&on)||!first||GAMESTATE!=0||!atomic_load(&twin)||(o=owner(c))<0){ oCardDown(c,m); return; }
    if(F(int,c,CARD_STATE)==0&&cnt[o]>=HALF) return;       // moi nguoi nua khay
    if(rdy[o]){ rdy[o]=0; showReady(o); }
    enter(o); oCardDown(c,m); leave();
}
/** Cac ham tim do theo ten, doc file luu: chay thay chu cua the. */
#define OWNED(H,O) static Fn O; static void H(void *c,void *m){ int o=atomic_load(&on)&&atomic_load(&twin)?owner(c):-1; if(o<0){ O(c,m); return; } enter(o); O(c,m); leave(); }
OWNED(hCardStart,oCardStart) OWNED(hSort,oSort)
static Fn oCardOver; static void hCardOver(void *c,void *m){
    int o=atomic_load(&on)&&atomic_load(&twin)?owner(c):-1; if(o<0){ oCardOver(c,m); return; }
    enter(o); oCardOver(c,m); leave(); void *g=got_(o?pairs[CHOOSER].b:pairs[CHOOSER].a); if(alive(g)) lay(trOf(g),L0+o);
}
static Fn oFill;
static void hFill(void *s,void *m){
    void *slot; if(!atomic_load(&on)||!(slot=realFind(newString("\xe9\x80\x89\xe5\x8d\xa1\xe6\xa0\xbc (0)")))){ oFill(s,m); return; }   // o khay dau tien
    int o=owner(s); if(o!=1){ views(); makeTwins(s,slot); o=0; }
    enter(o); oFill(s,m); leave(); lay(trOf(goOf(s)),L0+o);
}
static Fn oLike;
/** Ca hai cung bam "vao tran" thi moi vao; bam lan nua hoac doi the thi thoi san sang. */
static void hLike(void *s,void *m){
    int o; if(!atomic_load(&on)||!first||!atomic_load(&twin)||(o=owner(s))<0){ oLike(s,m); return; }
    if(GAMESTATE!=0||cnt[o]<1||(rdy[0]&&rdy[1])) return;
    rdy[o]^=1; showReady(o); LOG("nguoi %d san sang %d, %d the",o+1,rdy[o],cnt[o]);
    if(rdy[0]&&rdy[1]){ atomic_store(&twin,0); atomic_store(&profile,0); oLike(start0?start0:s,m); }
}
static void hShovel(void *s,void *m){ if(F(int,s,0x28)==0) shovel=s; oShovel(s,m); }
static Fn oShovelUp; static void hShovelUp(void *s,void *m){ if(F(int,s,0x28)==0) shovel=s; oShovelUp(s,m); }

// ---- cai dat
static void *sym(const char *n){ void *p=dlsym(lib,n); if(!p) LOG("thieu %s",n); return p; }
static int cb(struct dl_phdr_info *i,size_t n,void *d){ if(i->dlpi_name&&strstr(i->dlpi_name,"libil2cpp.so")){ base=i->dlpi_addr; return 1; } return 0; }
static int hook(const char *k,const char *m,void *h,Fn *o){
    void *c=classFrom(image,"",k); Method *x=c?methodFrom(c,m,0):0; if(!x){ LOG("khong thay %s.%s",k,m); return 0; }
    *o=(Fn)x->ptr; x->ptr=h; if(x->vptr) x->vptr=h; return 1;
}

/** MoveNext cua Wins.shengli duoc goi qua bang ham ao cua lop, nen phai doi ca o do. */
static int hookStep(void (*init)(void*)){
    void *(*nested)(void*,void**)=sym("il2cpp_class_get_nested_types"); const char *(*cname)(void*)=sym("il2cpp_class_get_name"); if(!nested||!cname) return 0;
    void *w=classFrom(image,"","Wins"), *it=0, *c; if(!w) return 0;
    while((c=nested(w,&it))) if(strstr(cname(c),"<shengli>")&&!strstr(cname(c),"DisplayClass")) break;
    if(!c){ LOG("khong thay shengli"); return 0; }
    init(c); Method *x=methodFrom(c,"MoveNext",0); if(!x) return 0;
    oStepF=(Fn)x->ptr; int n=0;
    for(int o=0x100;o<0x138+16*10;o+=8) if(F(void*,c,o)==(void*)oStepF&&F(void*,c,o+8)==(void*)x){ F(void*,c,o)=(void*)hStep; n++; }
    x->ptr=(void*)hStep; if(x->vptr) x->vptr=(void*)hStep;
    LOG("MoveNext: %d o",n); return n>0;
}

JNIEXPORT jboolean JNICALL Java_com_callmelonk_dual_Duo_install(JNIEnv *e,jclass k,jstring d,jstring wait){
    static int done; if(done) return done>0; done=-1;
    dl_iterate_phdr(cb,0); lib=dlopen("libil2cpp.so",RTLD_NOW|RTLD_NOLOAD); if(!base||!lib){ LOG("chua co il2cpp"); done=0; return 0; }
    static const uint32_t sig[]={0xa9bf4ffe,0};            // dau Application.get_persistentDataPath: stp x30,x19,[sp,#-16]!
    if(*(uint32_t*)(base+0x232301c)!=sig[0]){ LOG("khac ban game"); return 0; }
    void *(*domGet)(void)=sym("il2cpp_domain_get"); void *(*attach)(void*)=sym("il2cpp_thread_attach"); void (*detach)(void*)=sym("il2cpp_thread_detach");
    void **(*asms)(void*,size_t*)=sym("il2cpp_domain_get_assemblies"); void *(*img)(void*)=sym("il2cpp_assembly_get_image"); const char *(*iname)(void*)=sym("il2cpp_image_get_name");
    void *(*icall)(const char*)=sym("il2cpp_resolve_icall"); void (*init)(void*)=sym("il2cpp_runtime_class_init");
    newString=sym("il2cpp_string_new"); classFrom=sym("il2cpp_class_from_name"); methodFrom=sym("il2cpp_class_get_method_from_name");
    if(!domGet||!attach||!detach||!asms||!img||!iname||!icall||!init||!newString||!classFrom||!methodFrom) return 0;
    void *dom=domGet(), *th=attach(dom); size_t n=0; void *core=0,*ui=0,*urp=0; void **as=asms(dom,&n);
    for(size_t i=0;i<n;i++){ void *g=img(as[i]); const char *m=iname(g);
        if(!strcmp(m,"Assembly-CSharp.dll")) image=g; else if(!strcmp(m,"Unity.TextMeshPro.dll")) imgTMP=g; else if(!strcmp(m,"UnityEngine.CoreModule.dll")) core=g;
        else if(!strcmp(m,"UnityEngine.UIModule.dll")) ui=g; else if(!strcmp(m,"Unity.RenderPipelines.Universal.Runtime.dll")) urp=g; }
    pin=sym("il2cpp_gchandle_new"); pinned=sym("il2cpp_gchandle_get_target"); unpin=sym("il2cpp_gchandle_free"); newWide=sym("il2cpp_string_new_utf16");
    typeOf=sym("il2cpp_class_get_type"); typeObj=sym("il2cpp_type_get_object"); newObj=sym("il2cpp_object_new");
    if(!pin||!pinned||!unpin||!newWide||!typeOf||!typeObj||!newObj||!imgTMP||!core||!ui||!urp){ LOG("thieu thu vien %d%d%d%d",!!imgTMP,!!core,!!ui,!!urp); return 0; }
    cCamera=classFrom(core,"UnityEngine","Camera"); cGO=classFrom(core,"UnityEngine","GameObject"); cSprite=classFrom(core,"UnityEngine","SpriteRenderer"); cCanvas=classFrom(ui,"UnityEngine","Canvas");
    void *cUrp=classFrom(urp,"UnityEngine.Rendering.Universal","UniversalRenderPipeline"); if(!cCamera||!cGO||!cSprite||!cCanvas||!cUrp) return 0;
    int ok=0;
    if(image){
        cFirst=classFrom(image,"","First"); cCard=classFrom(image,"","CardClick"); cShovel=classFrom(image,"","ShovelBank");
        if(cFirst&&cCard&&cShovel){
            init(cFirst); init(cCard); init(cShovel);
            const char *s=(*e)->GetStringUTFChars(e,d,0); snprintf(dir,sizeof dir,"%s",s); (*e)->ReleaseStringUTFChars(e,d,s);
            char b[600]; snprintf(b,sizeof b,"%s/duo",dir); mkdir(b,0770); chmod(b,0770); for(int i=1;i<3;i++){ snprintf(b,sizeof b,"%s/duo/p%d",dir,i); mkdir(b,0770); chmod(b,0770); }
            s=(*e)->GetStringUTFChars(e,wait,0); snprintf(waitUtf,sizeof waitUtf,"%s",s); (*e)->ReleaseStringUTFChars(e,wait,s);
            realFind=(FindFn)icall((const char*)base+0x693ec3); realTag=(FindFn)icall((const char*)base+0x696523); realTags=(FindFn)icall((const char*)base+0x6b0b03);
            realPath=(PathFn)icall((const char*)base+0x6984a0);
            realLoad=(LoadFn)icall((const char*)base+0x6a894f); oTileDown=(Fn)(base+0x1283fa0);
            ok=realPath&&realLoad&&realFind&&realTag&&realTags&&F(uintptr_t,cUrp,0x1a8)==base+0x226c154&&hookStep(init)&&hook("Wins","OnMouseDown",hWin,&oWin)&&hook("First","Start",hFirstStart,&oFirstStart)
                &&hook("GameStart","Start",hMenuStart,&oMenuStart)&&hook("GameStart","Update",hMenu,&oMenu)
                &&hook("First","Update",hFirst,&oFirst)&&hook("CardClick","Update",hCard,&oCard)&&hook("CardClick","OnMouseDown",hCardDown,&oCardDown)
                &&hook("ShovelBank","OnMouseDown",hShovel,&oShovel)&&hook("ShovelBank","Update",hShovelUp,&oShovelUp)
                &&hook("guanqiaStart","Start",hFill,&oFill)&&hook("CardClick","Start",hCardStart,&oCardStart)&&hook("CardClick","OnMouseEnter",hCardOver,&oCardOver)&&hook("PaiXuAnniu","OnMouseDown",hSort,&oSort)&&hook("seedChooseBottom","OnMouseDown",hLike,&oLike);
            if(ok){ atomic_store((_Atomic(void*)*)(base+0x28891d8),(void*)path); atomic_store((_Atomic(void*)*)(base+0x288ac58),(void*)loadScene);
                atomic_store((_Atomic(void*)*)(base+0x288a450),(void*)hFind); atomic_store((_Atomic(void*)*)(base+0x288a428),(void*)hTag); atomic_store((_Atomic(void*)*)(base+0x288a430),(void*)hTags);
                oRender=F(RenderFn,cUrp,0x1a8); F(RenderFn,cUrp,0x1a8)=hRender; }   // o nho dem dia chi icall
        }
    }
    detach(th); done=ok?1:-1; LOG("cai dat %s base %lx",ok?"xong":"hong",(long)base); return ok;
}
JNIEXPORT void JNICALL Java_com_callmelonk_dual_Duo_enable(JNIEnv *e,jclass k,jboolean v){ atomic_store(&want,v?1:0); }
/** Nguoi vua cham o menu chinh: cua hang, so tay mo kho cua nguoi do. */
JNIEXPORT void JNICALL Java_com_callmelonk_dual_Duo_open(JNIEnv *e,jclass k,jint p){ if(atomic_load(&on)&&atomic_load(&winner)<0) atomic_store(&profile,p&1); }
JNIEXPORT jint JNICALL Java_com_callmelonk_dual_Duo_opened(JNIEnv *e,jclass k){ return atomic_load(&profile); }
/** 0, 1 = nguoi dang rut the; 2, 3 = dang khoe the cua nguoi 1, 2; -1 = khong. */
JNIEXPORT jint JNICALL Java_com_callmelonk_dual_Duo_winner(JNIEnv *e,jclass k){ int s=atomic_load(&show); return s>=0?2+s:atomic_load(&winner); }
/** true = moi nguoi mot khung chon the: cham cua nguoi 2 phai vao nua khung hinh cua nguoi 2. */
JNIEXPORT jboolean JNICALL Java_com_callmelonk_dual_Duo_twin(JNIEnv *e,jclass k){ return atomic_load(&twin)&&atomic_load(&on); }
JNIEXPORT jboolean JNICALL Java_com_callmelonk_dual_Duo_active(JNIEnv *e,jclass k){ return atomic_load(&on); }
JNIEXPORT jint JNICALL Java_com_callmelonk_dual_Duo_state(JNIEnv *e,jclass k){ return atomic_load(&on)&&cFirst&&first?GAMESTATE:-1; }
JNIEXPORT jint JNICALL Java_com_callmelonk_dual_Duo_selected(JNIEnv *e,jclass k,jint p){ return atomic_load(&sel[p&1]); }
/** Nguoi p cham slot the (0..4) hoac xeng (-2): bam lai lan nua thi bo chon. */
JNIEXPORT void JNICALL Java_com_callmelonk_dual_Duo_pick(JNIEnv *e,jclass k,jint p,jint slot){
    p&=1; if(slot!=SHOVEL&&(slot<0||slot>=HALF||slot>=cnt[p]||(atomic_load(&sel[p])!=slot&&!atomic_load(&ready[p][slot])))) return;
    atomic_store(&sel[p],atomic_load(&sel[p])==slot?NOSEL:slot);
}
JNIEXPORT void JNICALL Java_com_callmelonk_dual_Duo_plant(JNIEnv *e,jclass k,jint p,jint x,jint y){
    p&=1; int s=atomic_exchange(&sel[p],NOSEL); if(s!=NOSEL) push((Act){p,s,x,y});
}
