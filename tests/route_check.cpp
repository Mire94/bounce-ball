// Headless approximation of GameView's 120 Hz movement and collision code.
// No Android dependencies. Used to search for a legal input route to each goal.
// Keep in sync with GameView.kt when physics constants or collision logic change.
#include <algorithm>
#include <array>
#include <cmath>
#include <cstdint>
#include <iostream>
#include <fstream>
#include <sstream>
#include <map>
#include <limits>
#include <queue>
#include <string>
#include <unordered_set>
#include <vector>
using namespace std;
constexpr float HB=.4f, EPS=.001f, DT=1.f/120.f, INF=numeric_limits<float>::infinity();
struct State {
    float x=0,y=0,vx=0,vy=0,coyote=0,buf=0;
    bool ground=false,boost=false,jump=false,coasting=false;
    int event=0; // 0 playing, 1 dead, 2 complete
    int launches=0, decks=0;
    uint32_t rings=0;
};
vector<float> decodeCurve(string const &s){
    const string digits="0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz+/";
    vector<float> q;
    for(size_t i=0;i+2<s.size();i+=3)
        q.push_back(s[i]=='_'?NAN:float(digits.find(s[i])*4096+digits.find(s[i+1])*64+digits.find(s[i+2]))/512.f);
    return q;
}
struct Map {
    vector<string> rows;
    vector<float> roof;
    vector<float> roofGrade, roofTangent;
    float roofStep=.5f;
    vector<float> land,landGrade,landTangent;
    void setLand(string const &profile){
        land=decodeCurve(profile);landGrade.clear();landTangent.clear();
        for(size_t i=0;i+1<land.size();i++){
            float g=(land[i+1]-land[i])*8.f;
            landGrade.push_back(g);landTangent.push_back(g/sqrt(1.f+g*g));
        }
    }
    float groundFeet(float x,float *outGrade=nullptr,float radius=HB) const {
        float best=INF;if(outGrade)*outGrade=0;
        if(landGrade.empty())return best;
        int first=max(0,int(floor((x-radius)*8.f))),last=min(int(landGrade.size())-1,int(floor((x+radius)*8.f)));
        for(int i=first;i<=last;i++){
            float g=landGrade[i];if(!isfinite(g))continue;
            float l=i*.125f,px=clamp(x-radius*landTangent[i],l,l+.125f),dx=abs(x-px);
            if(dx>=radius)continue;
            float feet=land[i]+g*(px-l)+radius-sqrt(max(0.f,radius*radius-dx*dx));
            if(feet<best){best=feet;if(outGrade)*outGrade=g;}
        }
        return best;
    }
    bool blocks(float x,float y) const{return y+HB>groundFeet(x)+EPS;}

    void setRoof(string const &profile) {
        roof.clear();roofGrade.clear();roofTangent.clear();
        roofStep=profile[0]=='@'?.125f:.5f;
        if(profile[0]=='@')roof=decodeCurve(profile.substr(1));
        else for(char ch:profile)roof.push_back((ch<='9'?ch-'0':ch<='Z'?ch-'A'+10:ch-'a'+36)*.25f);
        for(size_t i=0;i+1<roof.size();i++){float g=(roof[i+1]-roof[i])/roofStep;roofGrade.push_back(g);roofTangent.push_back(g/sqrt(1.f+g*g));}
    }
    float roofLimit(float x) const {
        if(roofGrade.empty())return HB;
        float best=HB;
        int i0=max(0,int(floor((x-HB)/roofStep))),i1=min(int(roofGrade.size())-1,int(floor((x+HB)/roofStep)));
        for(int i=i0;i<=i1;i++){
            if(roof[i]==0.f&&roof[i+1]==0.f)continue;
            float l=i*roofStep,px=clamp(x+HB*roofTangent[i],l,l+roofStep),off=abs(x-px);
            if(off>=HB)continue;
            best=max(best,roof[i]+roofGrade[i]*(px-l)+sqrt(max(0.f,HB*HB-off*off)));
        }
        return best;
    }
    struct Gate{int left,right,top,floor;};
    vector<Gate> gates;
    int w=0,h=0;
    int landmark=-1,landmarkFloor=0,chapter=-1,stage=0;
    vector<pair<int,int>> ringCells;
    vector<float> ringCentersY;
    static constexpr float RING_BODY=.34f, RING_CLEARANCE=.035f;
    void setRings(){
        ringCells.clear();ringCentersY.clear();
        for(int r=0;r<h;r++)for(int c=0;c<w;c++)if(at(c,r)=='o'){
            ringCells.emplace_back(c,r);
            ringCentersY.push_back(min(r+.5f,groundFeet(c+.5f,nullptr,RING_BODY)-RING_BODY-RING_CLEARANCE));
        }
    }
    int ringCount(State const &s) const {return __builtin_popcount(unsigned(s.rings));}
    bool allRings(State const &s) const {return ringCount(s)==int(ringCells.size());}
    bool ringSearchAllowed(State const &s) const {
        // Every ring has a shared, reachable approach. A small allowance
        // permits braking or reversing to collect it before advancing.
        for(size_t i=0;i<ringCells.size();i++)
            if(!(s.rings&(1u<<i)) && s.x>ringCells[i].first+3.8f)return false;
        return true;
    }
    float ringSearchBias(State const &s) const {
        float bias=ringCount(s)*8.f;
        for(size_t i=0;i<ringCells.size();i++){
            if(s.rings&(1u<<i))continue;
            auto [c,r]=ringCells[i];
            float dx=abs(s.x-c-.5f);
            if(dx<3.f)bias+=max(0.f,3.f-dx-abs(s.y-ringCentersY[i])*.75f);
        }
        return bias;
    }
    bool allowed(State const &s,char lane) const {
        if(lane=='-')return true;
        for(auto g:gates){
            float mid=(g.left+g.right)*.5f;
            if(lane=='U' && s.x>=g.left+.05f && s.x<=mid && s.y>=g.top)return false;
            if(abs(s.x-mid)<.35f){
                if(lane=='U'&&s.y>=g.top)return false;
                if(lane=='L'&&s.y<=g.top+1.4f)return false;
            }
        }
        return true;
    }
    float laneBias(State const &s,char lane) const {
        float bias=0.f;
        for(auto g:gates){
            float mid=(g.left+g.right)*.5f;
            if(lane=='U'){
                // Reward an actual climb rather than punishing a ground-level
                // approach before there is a deck to jump onto. Keep the earned
                // bonus across the exit so there is no priority cliff.
                if(s.x>=mid+.5f)bias+=float(g.floor-g.top)*4.f;
                else if(s.x>=g.left-13.f)bias+=max(0.f,min(float(g.floor)-.4f-s.y,float(g.floor-g.top)))*4.f;
            }else if(lane=='L'){
                if(s.x>=mid+.5f)bias+=float(g.floor-g.top)*3.f;
                else if(s.x>=g.left-9.f)bias+=clamp(s.y-float(g.top),0.f,float(g.floor-g.top))*3.f;
            }
        }
        return bias;
    }
    char at(int c,int r) const { return c>=0&&c<w&&r>=0&&r<h?rows[r][c]:' '; }
    State spawn(char marker) const {
        for(int r=0;r<h;r++) for(int c=0;c<w;c++) if(at(c,r)==marker) {
            State s; s.x=c+.5f; s.y=r+.5f; return s;
        }
        return {};
    }
    bool ramp(char ch) const {return ch=='/'||ch=='\\'||ch=='u'||ch=='U'||ch=='D'||ch=='d';}
    bool terrain(char ch) const {return ch=='#'||ramp(ch);}
    float left(char ch) const {return ch=='/'||ch=='u'?1.f:ch=='U'||ch=='d'?.5f:0.f;}
    float right(char ch) const {return ch=='\\'||ch=='d'?1.f:ch=='u'||ch=='D'?.5f:0.f;}
    float grade(char ch) const {return right(ch)-left(ch);}
    float contactX(State const &s,char ch,int c) const {
        float g=grade(ch);
        float target=s.x-HB*g/sqrt(1.f+g*g);
        return clamp(target,float(c),c+1.f);
    }
    float reach(float offset) const {return offset==0.f?HB:sqrt(max(0.f,HB*HB-offset*offset));}
    float surface(State const &s,int r,int c) const {
        char ch=at(c,r);
        if(!terrain(ch)&&ch!='=')return INF;
        float px=contactX(s,ch,c),off=abs(s.x-px);
        if(off>=HB)return INF;
        float z=r+left(ch)+grade(ch)*(px-c);
        return z+HB-reach(off);
    }
    float floorBand(State const &s,float lo,float hi) const {
        float best=INF;
        float curved=groundFeet(s.x);if(curved>=lo&&curved<=hi)best=curved;
        for(int r=max(0,int(floor(lo))-1);r<=min(h-1,int(floor(hi)));r++)
            for(int c=max(0,int(floor(s.x-HB+EPS)));c<=min(w-1,int(floor(s.x+HB-EPS)));c++) {
                float z=surface(s,r,c);
                if(z>=lo&&z<=hi&&z<best) best=z;
            }
        return best;
    }
    bool hit(State const &s,float l,float t,float r,float b) const {
        return s.x+HB>l&&s.x-HB<r&&s.y+HB>t&&s.y-HB<b;
    }
    float segDist2(float x,float y,float ax,float ay,float bx,float by) const {
        float dx=bx-ax,dy=by-ay;
        float u=clamp(((x-ax)*dx+(y-ay)*dy)/(dx*dx+dy*dy),0.f,1.f);
        float ox=x-(ax+u*dx),oy=y-(ay+u*dy);
        return ox*ox+oy*oy;
    }
    bool spikeHit(State const &s,int col,int row,bool down) const {
        float x=s.x-col,y=s.y-row;
        if(down)y=1.f-y;
        float radius=HB*.86f,rr=radius*radius,tip=.28f+.035f,base=.86f-.012f;
        if(y+radius<tip||y-radius>base)return false;
        for(int i=0;i<3;i++){
            float left=.10f+i*(.80f/3.f)+.018f,right=.10f+(i+1)*(.80f/3.f)-.018f,mid=(left+right)*.5f;
            if(x+radius<left||x-radius>right)continue;
            if(y>=tip&&y<=base){
                float half=(right-left)*.5f*(y-tip)/(base-tip);
                if(x>=mid-half&&x<=mid+half)return true;
            }
            if(segDist2(x,y,left,base,mid,tip)<rr||segDist2(x,y,mid,tip,right,base)<rr||segDist2(x,y,right,base,left,base)<rr)return true;
        }
        return false;
    }
    float downhill(State const &s) const {
        if(!s.ground) return 0;
        float feet=s.y+HB,result=0.f,g=0.f;
        if(abs(groundFeet(s.x,&g)-feet)<=EPS*3.f)return g/sqrt(1.f+g*g);
        for(int r=max(0,int(floor(feet))-1);r<=min(h-1,int(floor(feet))+1);r++)
            for(int c=max(0,int(floor(s.x-HB+EPS)));c<=min(w-1,int(floor(s.x+HB-EPS)));c++){
                if(abs(surface(s,r,c)-feet)>EPS*3.f)continue;
                char ch=at(c,r);
                if(ch=='#'||ch=='=')return 0;
                float g=grade(ch);
                if(result*g<0)return 0;
                result=g;
            }
        return result;
    }
    bool debrisHit(State const &s,int c,int r,bool hanging) const {
        // Wide grounded debris or a hanging load: circle vs inset rectangle.
        float lx=s.x-c,ly=s.y-r;
        float dx=lx-clamp(lx,.08f,.92f);
        float dy=ly-clamp(ly,hanging?0.f:.65f,hanging?.84f:1.f);
        return dx*dx+dy*dy<(HB*.86f)*(HB*.86f);
    }
    void tick(State &s,int dir,bool jump) const {
        float slope=downhill(s);
        int feature=landmark>=0&&s.x>=landmark+1.f&&s.x<landmark+9.f&&
            s.y>=landmarkFloor-5.2f&&s.y<=landmarkFloor+1.2f?chapter:-1;
        float limit=feature==0&&s.ground?5.2f*.86f:5.2f;
        float traction=!s.ground?1.f:feature==2?1.35f:feature==3?.34f:1.f;
        float drift=feature==1?(stage%2==0?.65f:-.65f):feature==4&&s.ground?.9f:0.f;
        if(dir==0&&slope!=0){
            s.coasting=true;
            float a=slope*6.f-(s.vx-drift)*2.f*traction;
            s.vx=clamp(s.vx+a*DT,-5.2f,5.2f);
        }else{
            if(dir!=0||!s.ground)s.coasting=false;
            float d=(dir==0?(s.coasting?12.f:45.f):70.f+slope*dir*14.f)*traction*DT;
            float target=clamp(dir*limit+slope*.9f+drift,-limit,limit);
            s.vx=s.vx<target?min(s.vx+d,target):max(s.vx-d,target);
            if(abs(s.vx)<EPS)s.coasting=false;
        }
        if(jump&&!s.jump) s.buf=.12f;
        s.jump=jump;
        s.buf-=DT; s.coyote-=DT;
        if(s.ground)s.coyote=.1f;
        if(s.buf>0&&s.coyote>0) {s.vy=-12.f;s.boost=false;s.coasting=false;s.buf=0;s.coyote=0;s.ground=false;}
        s.vy+=(feature==5&&!s.ground?28.f*.80f:28.f)*DT;
        if(s.vy>=0)s.boost=false;
        if(!s.boost&&!jump&&s.vy<0)s.vy+=40.f*DT;
        s.vy=min(s.vy,22.f);
        float ox=s.x,oldGroundY=s.y;
        s.x=clamp(s.x+s.vx*DT,HB,w-HB);
        float requestedX=s.x,dx=abs(s.x-ox);
        bool following=s.ground&&s.vy>=0;
        if(following) {
            float feet=s.y+HB,band=dx*1.55f+2*EPS;
            float fl=floorBand(s,feet-band,feet+band);
            if(isfinite(fl))s.y=fl-HB;
        }
        int r0=floor(s.y-HB+EPS),r1=floor(s.y+HB-EPS);
        if(s.x>ox) {
            int c=floor(s.x+HB-EPS);
            if(ox<=c+EPS){
                float limit=s.x;
                for(int r=r0;r<=r1;r++)if(terrain(at(c,r))&&left(at(c,r))<1.f){
                    float off=abs(s.y-clamp(s.y,r+left(at(c,r)),r+1.f));
                    if(off<HB)limit=min(limit,c-reach(off));
                }
                if(limit<s.x-EPS){s.x=limit;s.vx=0;}
            }
        } else if(s.x<ox) {
            int c=floor(s.x-HB+EPS);
            if(ox>=c+1.f-EPS){
                float limit=s.x;
                for(int r=r0;r<=r1;r++)if(terrain(at(c,r))&&right(at(c,r))<1.f){
                    float off=abs(s.y-clamp(s.y,r+right(at(c,r)),r+1.f));
                    if(off<HB)limit=max(limit,c+1.f+reach(off));
                }
                if(limit>s.x+EPS){s.x=limit;s.vx=0;}
            }
        }
        if(following&&s.x!=requestedX){
            float feet=oldGroundY+HB,band=abs(s.x-ox)*1.55f+2*EPS;
            float fl=floorBand(s,feet-band,feet+band);
            s.y=isfinite(fl)?fl-HB:oldGroundY;
        }
        if(s.x!=ox&&blocks(s.x,s.y)){
            if(following){s.x=ox;s.y=oldGroundY;}
            else{
                float safe=ox,blocked=s.x;
                for(int j=0;j<7;j++){
                    float mid=(safe+blocked)*.5f;
                    if(blocks(mid,s.y))blocked=mid;else safe=mid;
                }
                s.x=safe;
            }
            s.vx=0;
        }
        if(s.x!=ox&&s.y<roofLimit(s.x)-EPS){
            if(following){s.x=ox;s.y=oldGroundY;}
            else{
                float safe=ox,blocked=s.x;
                for(int j=0;j<7;j++){
                    float mid=(safe+blocked)*.5f;
                    if(s.y>=roofLimit(mid)-EPS)safe=mid;else blocked=mid;
                }
                s.x=safe;
            }
            s.vx=0;
        }
        float oy=s.y;
        bool wasGround=s.ground;
        s.y+=s.vy*DT;s.ground=false;
        int c0=max(0,int(floor(s.x-HB+EPS))),c1=min(w-1,int(floor(s.x+HB-EPS)));
        if(s.vy>=0) {
            float landing=floorBand(s,oy+HB-abs(s.x-ox)-EPS,s.y+HB+EPS);
            if(isfinite(landing)){
                s.y=landing-HB;s.vy=0;s.ground=true;s.boost=false;
                if(!wasGround) for(int c=c0;c<=c1;c++)if(at(c,int(round(landing)))=='='){s.decks++;break;}
            }
        } else {
            int r=floor(s.y-HB);
            for(int c=c0;c<=c1;c++)if(terrain(at(c,r))&&oy-HB>=r+1.f-EPS){
                s.y=r+1.f+HB;s.vy=0;s.boost=false;break;
            }
        }
        float ceiling=roofLimit(s.x);
        if(s.y<ceiling){s.y=ceiling;s.vy=max(s.vy,0.f);s.boost=false;s.ground=false;}
        for(size_t j=0;j<ringCells.size();j++){
            if(s.rings&(1u<<j))continue;
            float dx=s.x-ringCells[j].first-.5f;
            if(abs(dx)>HB+.28f)continue;
            float dy=s.y-ringCentersY[j];
            if(dx*dx+dy*dy<=(HB+.28f)*(HB+.28f))s.rings|=uint32_t(1u<<j);
        }
        for(int r=max(0,int(floor(s.y-HB)));r<=min(h-1,int(floor(s.y+HB)));r++){
            for(int c=max(0,int(floor(s.x-HB)));c<=min(w-1,int(floor(s.x+HB)));c++){
                char ch=at(c,r);
                if(((ch=='^'||ch=='v')&&spikeHit(s,c,r,ch=='v')) ||
                   ((ch=='~'||ch=='!'||ch=='x')&&s.y+HB>r+.35f) ||
                   ((ch=='p'||ch=='h') && debrisHit(s,c,r,ch=='h')) ||
                   (ch=='a'&&((s.x-(c+.5f))*(s.x-(c+.5f))+(s.y-(r+.55f))*(s.y-(r+.55f)))<(HB*.86f+.32f)*(HB*.86f+.32f))){
                    s.event=1;return;
                }
                if(ch=='b'&&s.vy>=0&&hit(s,c+.08f,r+.40f,c+.92f,r+1.f)){
                    s.vy=-19.f;s.ground=false;s.boost=true;s.coasting=false;s.coyote=0;s.buf=0;s.launches++;
                }
                if(ch=='G'){s.event=2;return;}
            }
        }
        if(s.y>h+2.f)s.event=1;
    }
};
struct Node {State s;int parent,action,depth;};
uint64_t key(State const &s) {
    uint64_t k=llround(s.x*20);
    k=(k<<12)|uint64_t(llround(s.y*20));
    k=(k<<6)|uint64_t(llround((s.vx+6)*4));
    k=(k<<8)|uint64_t(llround((s.vy+20)*4));
    k=(k<<1)|s.ground;k=(k<<1)|s.boost;k=(k<<1)|s.jump;k=(k<<1)|s.coasting;
    k=(k<<4)|uint64_t(clamp(int(round(s.coyote/DT)),0,15));
    k=(k<<4)|uint64_t(clamp(int(round(s.buf/DT)),0,15));
    return k;
}
bool search(Map const &m,char start,string &route,State &end,size_t &visitedCount,int ticks,char lane='-',bool collect=false,size_t cap=350000) {
    vector<Node> nodes; nodes.reserve(cap);
    struct SearchKey {
        uint64_t motion; uint32_t rings;
        bool operator==(const SearchKey &other) const {return motion==other.motion && rings==other.rings;}
    };
    struct SearchKeyHash {
        size_t operator()(const SearchKey &k) const {return hash<uint64_t>{}(k.motion) ^ (uint64_t(k.rings)*0x9e3779b97f4a7c15ULL);}
    };
    unordered_set<SearchKey,SearchKeyHash> visited;
    priority_queue<pair<float,int>> pq;
    State init=m.spawn(start);
    auto stateKey=[&](State const &s){return SearchKey{key(s),collect?s.rings:0u};};
    nodes.push_back({init,-1,-1,0});pq.push({init.x,0});visited.insert(stateKey(init));
    constexpr array<int,6> dirs={1,1,0,0,-1,-1};
    while(!pq.empty()&&nodes.size()<cap){
        int idx=pq.top().second;pq.pop();
        Node base=nodes[idx];
        for(int a=0;a<6;a++){
            State s=base.s;
            for(int i=0;i<ticks&&!s.event;i++){
                m.tick(s,dirs[a],a%2==1);
                if(!m.allowed(s,lane)||(collect&&!m.ringSearchAllowed(s))){s.event=1;break;}
            }
            if(s.event==1)continue;
            if(s.event==2){
                if(collect&&!m.allRings(s))continue;
                end=s;visitedCount=nodes.size();
                route=char('0'+a);
                for(int n=idx;nodes[n].parent!=-1;n=nodes[n].parent)route+=char('0'+nodes[n].action);
                reverse(route.begin(),route.end());
                return true;
            }
            if(!visited.insert(stateKey(s)).second)continue;
            int dep=base.depth+1;
            int ni=nodes.size();nodes.push_back({s,idx,a,dep});
            pq.push({s.x-.012f*dep+(s.ground?.015f:0.f)+m.laneBias(s,lane)+(collect?m.ringSearchBias(s):0.f),ni});
        }
    }
    visitedCount=nodes.size();
    if((lane=='U'||lane=='L')&&cap>=350000) {
        auto it=max_element(nodes.begin(),nodes.end(),[](Node const &a,Node const &b){return a.s.x<b.s.x;});
        cerr<<"DEBUG stopped x="<<it->s.x<<" y="<<it->s.y<<" ticks="<<ticks<<endl;
    }
    return false;
}
struct Proof {int ticks=12;string route;};
bool replay(Map const &m,Proof const &proof,char lane,State &end){
    if(proof.route.empty()||proof.ticks<1)return false;
    auto s=m.spawn(lane=='-'?'C':'S');
    constexpr array<int,6> dirs={1,1,0,0,-1,-1};
    for(char a:proof.route){
        if(a<'0'||a>'5')return false;
        for(int j=0;j<proof.ticks&&!s.event;j++){
            m.tick(s,dirs[a-'0'],(a-'0')%2==1);
            if(!m.allowed(s,lane)){s.event=1;break;}
        }
        if(s.event)break;
    }
    end=s;
    return s.event==2&&(lane!='A'||m.allRings(s));
}
// Independent closest-point distance to the actual visible top segments,
// rather than using the new floorSurface() implementation to judge itself.
float topDistance(Map const &m,State const &s){
    float closest=INF;
    for(int r=0;r<m.h;r++)for(int c=0;c<m.w;c++){
        char ch=m.at(c,r);
        if(!m.terrain(ch)&&ch!='=')continue;
        float ax=c,ay=r+m.left(ch);
        float dx=1.f,dy=m.grade(ch);
        float t=clamp(((s.x-ax)*dx+(s.y-ay)*dy)/(dx*dx+dy*dy),0.f,1.f);
        closest=min(closest,hypot(s.x-(ax+t*dx),s.y-(ay+t*dy)));
    }
    return closest;
}
Map contactCourse(char slope){
    Map m;m.w=12;m.h=12;m.rows=vector<string>(m.h,string(m.w,' '));
    for(int c=0;c<m.w;c++){
        int k=slope=='/'?c:m.w-1-c;
        int top=k<4?10:k==4?9:8;
        for(int r=top;r<m.h;r++)m.rows[r][c]='#';
        if(k==4||k==5)m.rows[top][c]=slope;
    }
    return m;
}
bool contactSmoke(){
    bool all=true;
    for(char slope:{'/','\\'}){
        Map m=contactCourse(slope);
        int dir=slope=='/'?1:-1;
        State s;s.x=slope=='/'?2.5f:9.5f;s.y=10.f-HB;s.ground=true;
        float maxError=0.f;int rampFrames=0,airFrames=0;
        auto inspect=[&](){
            float err=abs(topDistance(m,s)-HB);
            maxError=max(maxError,err);
            if(m.downhill(s)!=0)rampFrames++;
            if(!s.ground)airFrames++;
        };
        // Roll up two continuous ramp tiles, then back down to the flat approach.
        for(int t=0;t<360&&(dir==1?s.x<8.f:s.x>4.f);t++){
            m.tick(s,dir,false);inspect();
        }
        bool topped=slope=='/'?s.x>=8.f:s.x<=4.f;
        for(int t=0;t<360&&(dir==1?s.x>2.5f:s.x<9.5f);t++){
            m.tick(s,-dir,false);inspect();
        }
        bool returned=slope=='/'?s.x<=2.5f:s.x>=9.5f;
        bool rolled=topped&&returned&&rampFrames>=20&&airFrames==0&&maxError<.0035f;
        cout<<"SMOKE circle contact and seamless roll "<<slope<<": "<<(rolled?"PASS":"FAIL")
            <<" max_radius_error="<<maxError<<" ramp_frames="<<rampFrames<<" air_frames="<<airFrames<<endl;
        all&=rolled;
        // A straight fall must stop at the exact circular tangent on either incline.
        State drop;drop.x=slope=='/'?4.5f:7.5f;drop.y=5.f;
        for(int t=0;t<180&&!drop.ground;t++)m.tick(drop,0,false);
        float impactError=abs(topDistance(m,drop)-HB);
        bool landed=drop.ground&&m.downhill(drop)!=0&&impactError<.0035f;
        cout<<"SMOKE circular ramp landing "<<slope<<": "<<(landed?"PASS":"FAIL")
            <<" radius_error="<<impactError<<endl;all&=landed;
    }
    return all;
}
bool shallowContactSmoke(){
    Map m;m.w=16;m.h=12;m.rows=vector<string>(12,string(16,' '));
    for(int c=0;c<16;c++)for(int r=10;r<12;r++)m.rows[r][c]='#';
    m.rows[9].replace(4,4,"uUDd");
    m.rows[10].replace(10,2,"DU");
    State s;s.x=2.5f;s.y=10.f-HB;s.ground=true;
    float error=0.f;int air=0,rampFrames=0;
    auto inspect=[&](){
        error=max(error,abs(topDistance(m,s)-HB));
        if(!s.ground)air++;
        if(m.downhill(s)!=0)rampFrames++;
    };
    for(int t=0;t<600&&s.x<13.5f;t++){m.tick(s,1,false);inspect();}
    bool crossed=s.x>=13.5f;
    for(int t=0;t<600&&s.x>2.5f;t++){m.tick(s,-1,false);inspect();}
    bool rolled=crossed&&s.x<=2.5f&&air==0&&rampFrames>=40&&error<.0035f;
    cout<<"SMOKE shallow hill and dip, both directions: "<<(rolled?"PASS":"FAIL")
        <<" max_radius_error="<<error<<" air_frames="<<air<<" ramp_frames="<<rampFrames<<endl;
    bool all=rolled;
    for(int c:{4,5,6,7,10,11}){
        State drop;drop.x=c+.5f;drop.y=6.f;
        for(int t=0;t<180&&!drop.ground;t++)m.tick(drop,0,false);
        float e=abs(topDistance(m,drop)-HB);
        bool landed=drop.ground&&m.downhill(drop)!=0&&e<.0035f;
        cout<<"SMOKE shallow ramp landing "<<m.at(c,c<8?9:10)<<": "<<(landed?"PASS":"FAIL")<<" radius_error="<<e<<endl;
        all&=landed;
    }
    return all;
}
// Independent closest-point geometry verifies the underside contact, rather
// than using roofLimit to decide whether roofLimit works.
float roofDistance(Map const &m,State const &s){
    float best=INF;
    for(size_t i=0;i+1<m.roof.size();i++){
        if(m.roof[i]==0.f&&m.roof[i+1]==0.f)continue;
        float ax=i*.5f,ay=m.roof[i],dx=.5f,dy=m.roof[i+1]-ay;
        float t=clamp(((s.x-ax)*dx+(s.y-ay)*dy)/(dx*dx+dy*dy),0.f,1.f);
        best=min(best,hypot(s.x-ax-t*dx,s.y-ay-t*dy));
    }
    return best;
}
bool tunnelContactSmoke(){
    Map m;m.w=14;m.h=12;m.rows=vector<string>(12,string(14,' '));
    for(int c=0;c<m.w;c++)for(int r=10;r<12;r++)m.rows[r][c]='#';
    // Zero-depth portal, ascending shoulder, level vault, exit shoulder.
    string profile="0000026AEIMOOOOOMIEA620000000";
    m.setRoof(profile);
    bool all=true;
    for(float x:{3.5f,5.f,6.5f,8.f,9.5f}){
        State s;s.x=x;s.y=m.roofLimit(x)+.8f;s.vy=-9.f;
        bool touched=false;float err=INF;
        for(int t=0;t<35;t++){
            m.tick(s,0,true);
            if(s.vy>=0.f){err=abs(roofDistance(m,s)-HB);touched=err<.0035f;break;}
        }
        cout<<"SMOKE tunnel underside tangent x="<<x<<": "<<(touched?"PASS":"FAIL")<<" radius_error="<<err<<endl;
        all&=touched;
    }
    State s;s.x=3.25f;s.y=m.roofLimit(s.x)+.005f;s.vx=5.2f;
    bool clear=true,blocked=false;
    float minDistance=INF;
    for(int t=0;t<360&&s.x<12.f;t++){
        m.tick(s,1,false);
        if(abs(s.vx)<EPS)blocked=true;
        float d=roofDistance(m,s);
        minDistance=min(minDistance,d);
        if(d<HB-.0035f)clear=false;
        int i=clamp(int(floor(s.x*2.f)),0,int(m.roof.size())-2);
        float actual=m.roof[i]+(m.roof[i+1]-m.roof[i])*(s.x*2.f-i);
        if(s.y<actual)clear=false;
    }
    bool crossed=clear&&blocked&&s.x>=12.f;
    cout<<"SMOKE sloped tunnel shoulder (airborne horizontal contact): "<<(crossed?"PASS":"FAIL")<<" minimum_radius="<<minDistance<<" x="<<s.x<<endl;
    all&=crossed;
    return all;
}
bool terrainFeatureSmoke(){
    Map m;m.w=20;m.h=12;m.rows=vector<string>(m.h,string(m.w,' '));
    for(int r=10;r<12;r++)m.rows[r]=string(m.w,'#');
    m.landmark=3;m.landmarkFloor=10;
    State s;s.x=7.f;s.y=9.6f;s.ground=true;s.vx=5.2f;
    auto normal=s;m.chapter=-1;m.tick(normal,1,false);
    auto moss=s;m.chapter=0;m.tick(moss,1,false);
    bool forest=moss.vx<normal.vx&&moss.vx>4.4f;
    s.vx=3.f;
    auto plain=s;m.chapter=-1;m.tick(plain,0,false);
    auto stone=s;m.chapter=2;m.tick(stone,0,false);
    auto ice=s;m.chapter=3;m.tick(ice,0,false);
    bool traction=stone.vx<plain.vx&&ice.vx>plain.vx;
    s.vx=0.f;
    auto breeze=s;m.chapter=1;m.stage=0;m.tick(breeze,0,false);
    auto reverse=s;m.stage=1;m.tick(reverse,0,false);
    auto belt=s;m.chapter=4;m.tick(belt,0,false);
    bool drift=breeze.vx>0.f&&reverse.vx<0.f&&belt.vx>0.f;
    s.ground=false;s.y=8.f;s.vy=0.f;
    auto air=s;m.chapter=-1;m.tick(air,0,false);
    auto up=s;m.chapter=5;m.tick(up,0,false);
    bool lift=up.vy<air.vy&&up.vy>0.f;
    // No special traction outside the signed landmark area.
    s.ground=true;s.x=15.f;s.y=9.6f;s.vx=3.f;
    auto away=s;m.chapter=3;m.tick(away,0,false);
    bool local=abs(away.vx-plain.vx)<EPS;
    bool pass=forest&&traction&&drift&&lift&&local;
    cout<<"SMOKE six localized terrain effects: "<<(pass?"PASS":"FAIL")<<endl;
    return pass;
}
bool smoothGroundSmoke(){
    Map m;m.w=18;m.h=16;m.rows=vector<string>(m.h,string(m.w,' '));
    const string alphabet="0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz+/";
    string encoded;
    for(int i=0;i<=m.w*8;i++){
        float x=i*.125f;
        // Smooth cosine hill, followed by a valley. Every test surface is
        // sampled and quantized exactly as in the committed Kotlin data.
        float y=12.f-1.5f*(1.f-cos(x*float(3.141592653589793)/4.f));
        int n=int(round(y*512.f));
        encoded+=alphabet[n/4096];encoded+=alphabet[n/64%64];encoded+=alphabet[n%64];
    }
    m.setLand(encoded);
    auto distance=[&](float x,float y){
        float smallest=INF;
        for(size_t i=0;i+1<m.land.size();++i)
            smallest=min(smallest,m.segDist2(x,y,i*.125f,m.land[i],(i+1)*.125f,m.land[i+1]));
        return sqrt(smallest);
    };
    float maxError=0.f;
    for(int i=5;i<135;i++){
        float x=i*.125f+.035f;
        float y=m.groundFeet(x)-HB;
        maxError=max(maxError,abs(distance(x,y)-HB));
    }
    State s;s.x=.8f;s.y=m.groundFeet(s.x)-HB;s.ground=true;
    int airborne=0;float worstError=0;
    for(int i=0;i<440&&s.x<14.9f;i++){
        m.tick(s,1,false);
        if(!s.ground)airborne++;
        worstError=max(worstError,abs(distance(s.x,s.y)-HB));
    }
    State uphill;uphill.x=2.f;uphill.y=m.groundFeet(uphill.x)-HB;uphill.ground=true;
    State downhill;downhill.x=6.f;downhill.y=m.groundFeet(downhill.x)-HB;downhill.ground=true;
    for(int i=0;i<25;i++){m.tick(uphill,0,false);m.tick(downhill,0,false);}
    bool pass=maxError<.0025f&&worstError<.004f&&airborne==0&&s.x>=14.9f&&uphill.vx<0&&downhill.vx>0;
    cout<<"SMOKE curved hill/valley circular tangency, uninterrupted rolling and downhill gravity: "
        <<(pass?"PASS":"FAIL")<<" contact_error="<<maxError<<" rolling_error="<<worstError<<" airborne="<<airborne<<" reached="<<s.x<<" up_v="<<uphill.vx<<" down_v="<<downhill.vx<<endl;
    return pass;
}
bool smoke(){
    bool all=smoothGroundSmoke();
    all=terrainFeatureSmoke()&&all;
    all=contactSmoke()&&all;
    all=tunnelContactSmoke()&&all;
    all=shallowContactSmoke()&&all;
    // Build a supported rising/falling ramp and rest the ball at the midpoint.
    for(char slope:{'/','\\'}){
        Map m;m.w=9;m.h=12;m.rows=vector<string>(12,string(9,' '));
        for(int c=0;c<9;c++){
            int top=slope=='/'?(c<4?10:9):(c<5?9:10);
            for(int r=top;r<12;r++)m.rows[r][c]='#';
        }
        // Ramp at x=4 joins two flat platforms.
        m.rows[9][4]=slope;m.rows[10][4]='#';
        State s;s.x=4.5f;s.y=m.surface(s,9,4)-HB;s.ground=true;
        float peak=0.f,vQuarter=0.f,coastStart=0.f;bool startedCoast=false;
        for(int t=0;t<240;t++){
            m.tick(s,0,false);
            peak=max(peak,abs(s.vx));
            if(t==29)vQuarter=abs(s.vx);
            if(!startedCoast&&m.downhill(s)==0&&s.ground&&abs(s.vx)>0.01f){
                startedCoast=true;coastStart=s.x;
            }
        }
        bool pass=(slope=='/'?s.x<4.f:s.x>5.f)&&abs(s.vx)<.01f &&
            vQuarter>0.8f&&vQuarter<1.5f&&peak<3.01f&&startedCoast&&abs(s.x-coastStart)>.04f;
        cout<<"SMOKE gentle idle downhill "<<slope<<": "<<(pass?"PASS":"FAIL")
            <<" v_0.25s="<<vQuarter<<" peak="<<peak<<" flat_coast="<<abs(s.x-coastStart)<<" x="<<s.x<<endl;
        all &= pass;
        State incoming;incoming.x=4.5f;incoming.y=m.surface(incoming,9,4)-HB;incoming.ground=true;
        incoming.vx=slope=='/'?-5.2f:5.2f;
        m.tick(incoming,0,false);
        bool momentum=abs(incoming.vx)>5.f&&abs(incoming.vx)<5.2f;
        cout<<"SMOKE slope release momentum "<<slope<<": "<<(momentum?"PASS":"FAIL")<<" v_1tick="<<abs(incoming.vx)<<endl;
        all &= momentum;
    }
    // Spring must still cross a gap and land high without pressing Jump.
    {
        Map m;m.w=24;m.h=12;m.rows=vector<string>(12,string(m.w,' '));
        for(int c=0;c<m.w;c++){
            if(c<6||c>=15){m.rows[10][c]='#'; m.rows[11][c]='#';}
            else m.rows[11][c]='x';
        }
        m.rows[9][1]='S';m.rows[9][5]='b';m.rows[9][21]='G';
        for(int c=7;c<=12;c++)m.rows[6][c]='=';
        State s=m.spawn('S');
        for(int t=0;t<1500&&!s.event;t++)m.tick(s,1,false);
        bool pass=s.event==2&&s.launches>=1&&s.decks>=1;
        cout<<"SMOKE spring launch without Jump: "<<(pass?"PASS":"FAIL")<<endl;all &= pass;
    }
    for(char hazard:{'^','v','a','p','h','~','!','x'}){
        Map m;m.w=5;m.h=12;m.rows=vector<string>(12,string(5,' '));
        int row=9;m.rows[row][2]=hazard;
        State s;s.x=2.5f;s.y=((hazard=='v'||hazard=='h')?9.15f:9.65f);
        m.tick(s,0,false);
        bool pass=s.event==1;cout<<"SMOKE hazard "<<hazard<<": "<<(pass?"PASS":"FAIL")<<endl;all &= pass;
    }
    // Ring collision follows the visible circular pickup and each coordinate
    // contributes at most one bit, even on repeated contact.
    {
        Map m;m.w=8;m.h=12;m.rows=vector<string>(12,string(8,' '));
        m.rows[10]=string(8,'#');m.rows[11]=string(8,'#');
        m.rows[9][2]='o';m.rows[9][5]='o';m.setRings();
        State s;s.x=2.5f;s.y=9.6f;s.ground=true;
        for(int t=0;t<20;t++)m.tick(s,0,false);
        bool once=m.ringCount(s)==1;
        s.x=4.88f;s.y=8.94f;s.ground=false;s.vx=0;s.vy=0;
        m.tick(s,0,false);
        bool miss=m.ringCount(s)==1;
        s.x=5.5f;s.y=9.6f;s.ground=true;s.vx=0;s.vy=0;
        for(int t=0;t<20;t++)m.tick(s,0,false);
        bool pass=once&&miss&&m.ringCount(s)==2;
        cout<<"SMOKE visible ring contact and no duplicate pickups: "<<(pass?"PASS":"FAIL")<<endl;
        all&=pass;
    }
    return all;
}
// Candidate rings actually touched by a successful control trace. Reject
// hidden placements and separate rings from the visible hazards and decks.
void emitRingSites(Map const &m,Proof const &p,char lane,int level){
    State q=m.spawn('S');
    vector<vector<float>> score(m.h,vector<float>(m.w,INF));
    vector<vector<char>> kind(m.h,vector<char>(m.w,'g'));
    constexpr array<int,6> dirs={1,1,0,0,-1,-1};
    for(char a:p.route)for(int j=0;j<p.ticks&&!q.event;j++){
        m.tick(q,dirs[a-'0'],(a-'0')%2==1);
        for(int c=max(3,int(floor(q.x-1)));c<=min(m.w-4,int(floor(q.x+1)));c++){
            float x=c+.5f;
            if(abs(x-q.x)>.63f)continue;
            for(int r=max(1,int(floor(q.y-1)));r<=min(m.h-2,int(floor(q.y+1)));r++){
                if(m.at(c,r)!=' ')continue;
                float limit=m.groundFeet(x,nullptr,Map::RING_BODY)-Map::RING_BODY-Map::RING_CLEARANCE;
                float cy=min(r+.5f,limit);
                if(r+.5f-cy>.45f||cy<m.roofLimit(x)+.025f)continue;
                float dist=hypot(q.x-x,q.y-cy);
                if(dist>.60f)continue;
                bool clear=true,onDeck=false,nearRisk=false;
                for(int cc=max(0,c-2);cc<=min(m.w-1,c+2);cc++){
                    for(int rr=max(0,r-4);rr<=min(m.h-1,r+4);rr++){
                        char ch=m.at(cc,rr);
                        if(ch=='='&&abs(x-cc-.5f)<.85f){
                            // Artwork has a physical-looking underside up to
                            // .62 tiles thick; rings must not overlap it.
                            if(cy+.34f>rr&&cy-.34f<rr+.65f)clear=false;
                            if(cy<rr&&rr-cy<.85f&&cc==c)onDeck=true;
                        }
                        if(ch=='^'||ch=='a'||ch=='v'||ch=='b'||ch=='p'||ch=='h'){
                            float d=hypot(x-cc-.5f,cy-rr-.5f);
                            if(d<1.05f)clear=false;
                            if(d<2.7f)nearRisk=true;
                        }
                        if(ch=='S'||ch=='C'||ch=='G')if(hypot(x-cc-.5f,cy-rr-.5f)<1.0f)clear=false;
                        if((ch=='~'||ch=='!'||ch=='x')&&cc==c&&cy+.34f>=rr+.2f)clear=false;
                    }
                }
                if(!clear)continue;
                float ground=m.groundFeet(x)-HB;
                bool airborne=!isfinite(ground)||ground-cy>1.0f;
                // Prefer a pickup on a deck, or following a purposeful jump
                // arc. Do not float rings randomly above an empty flat.
                if(airborne&&!onDeck&&!nearRisk&&isfinite(ground))continue;
                char type=onDeck?'d':airborne?'a':'g';
                float val=dist+(type=='g'?.15f:0.f);
                if(val<score[r][c]){score[r][c]=val;kind[r][c]=type;}
            }
        }
    }
    cout<<"SITES "<<level;
    for(int r=0;r<m.h;r++)for(int c=0;c<m.w;c++)if(isfinite(score[r][c]))
        cout<<" "<<c<<","<<r<<","<<kind[r][c]<<","<<int(score[r][c]*1000);
    cout<<endl;
}

int main(int argc,char**argv){
    bool lowerPlan=argc>1&&string(argv[1])=="--plan-lower";
    bool plan=(argc>1&&string(argv[1])=="--plan")||lowerPlan;
    map<pair<int,char>,Proof> witnesses;
    if(argc>2&&string(argv[1])=="--witnesses"){
        ifstream file(argv[2]);int level,ticks;char lane;string route;
        while(file>>level>>lane>>ticks>>route)witnesses[{level,lane}]={ticks,route};
    }
    int selected=0;
    if(plan&&argc>2)selected=stoi(argv[2]);
    else if(argc>3&&string(argv[1])=="--witnesses")selected=stoi(argv[3]);
    else if(argc>1&&!plan&&string(argv[1])!="--witnesses")selected=stoi(argv[1]);
    int count;cin>>count;cin.ignore();bool all=smoke();
    for(int i=1;i<=count;i++){
        string name;getline(cin,name);Map m;cin>>m.h;cin.ignore();
        for(int r=0;r<m.h;r++){string line;getline(cin,line);m.rows.push_back(line);}
        m.w=m.rows[0].size();string profile,land;getline(cin,profile);getline(cin,land);m.setRoof(profile);m.setLand(land);
        int gates;cin>>gates;
        for(int j=0;j<gates;j++){Map::Gate g;cin>>g.left>>g.right>>g.top>>g.floor;m.gates.push_back(g);}
        cin>>m.landmark>>m.landmarkFloor;cin.ignore();
        m.chapter=(i-1)/5;m.stage=i-1;
        m.setRings();
        if(selected&&selected!=i)continue;
        vector<char> lanes=plan?vector<char>{'A'}:m.gates.empty()?vector<char>{'A','-'}:vector<char>{'A','L','U','-'};
        for(char lane:lanes){
            char start=lane=='-'?'C':'S';
            char constraint=plan&&!m.gates.empty()?(lowerPlan?'L':'U'):lane;
            string route;State end;size_t visited=0;bool ok=false;int ticks=8;
            auto found=witnesses.find({i,lane});
            if(found!=witnesses.end()){
                Proof p=found->second;
                ok=replay(m,p,constraint,end);
                if(ok){ticks=p.ticks;route=p.route;}
            }
            if(!ok)for(int t:{12,8,6,4}){
                ticks=t;
                if((ok=search(m,start,route,end,visited,t,constraint,!plan&&lane=='A')))break;
            }
            bool routeOk=ok&&(plan||lane!='A'||m.allRings(end));
            cout<<i<<" "<<name<<" "<<(lane=='A'?"ALL-RINGS":lane=='U'?"UPPER":lane=='L'?"LOWER":"CHECKPOINT")<<" "<<(routeOk?"PASS":"FAIL")<<" ("<<visited<<" states)";
            if(ok)cout<<" rings="<<m.ringCount(end)<<"/"<<m.ringCells.size()<<" launches="<<end.launches<<" decks="<<end.decks<<" ticks="<<ticks<<" route="<<route;
            cout<<endl;all&=routeOk;
            if(plan&&ok)emitRingSites(m,{ticks,route},constraint,i);
        }
    }
    return all?0:1;
}
