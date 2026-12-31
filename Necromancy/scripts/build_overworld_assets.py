import gzip, json, random, struct, zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
DATA = ROOT / 'src/main/resources/data/necromancy'
NS = 'necromancy:'
MC = 'minecraft:'

def write(path, value):
    path = DATA / path
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(value, indent=2) + '\n', encoding='utf-8')

# Minimal NBT encoder for vanilla structure templates.
def string(s):
    b = s.encode(); return struct.pack('>H', len(b)) + b

def payload(t, v):
    if t == 1: return struct.pack('>b', v)
    if t == 3: return struct.pack('>i', v)
    if t == 6: return struct.pack('>d', v)
    if t == 8: return string(v)
    if t == 9:
        kind, values = v
        return bytes([kind]) + struct.pack('>i', len(values)) + b''.join(payload(kind, a) for a in values)
    if t == 10: return b''.join(bytes([kind]) + string(k) + payload(kind, a) for k, (kind,a) in v.items()) + b'\0'
    raise ValueError(t)

def integer(v): return (3,v)
def text(v): return (8,v)
def seq(t,v): return (9,(t,v))
def compound(v): return (10,v)

class Plan:
    def __init__(self, width, seed):
        self.width = width; self.r = random.Random(seed); self.blocks = {}; self.entities = []
    def put(self,x,y,z,b,props=None,nbt=None):
        assert 0 <= x < self.width and 0 <= z < self.width and y >= 0, (x,y,z)
        self.blocks[x,y,z] = (b, tuple(sorted((props or {}).items())), nbt)
    def box(self,x,y,z,w,h,d,b,props=None):
        for a in range(x,x+w):
            for c in range(z,z+d):
                for q in range(y,y+h): self.put(a,q,c,b,props)
    def entity(self,x,y,z,kind):
        self.entities.append({'pos':seq(6,[x+.5,y,z+.5]),'blockPos':seq(3,[x,y,z]),'nbt':compound({'id':text(MC+kind),'PersistenceRequired':(1,1)})})
    def chest(self,x,y,z):
        self.put(x,y,z,'chest',{'facing':'south','type':'single','waterlogged':'false'},{'id':text(MC+'chest'),'LootTable':text(NS+'chests/overworld_supplies')})
    def roof(self,x,y,z,w,d):
        # Stepped dark tile roof with turned-up eaves and a long raised ridge.
        for k in range(min(w,d)//2+1):
            ww,dd=w+2-2*k,d+2-2*k
            if ww<1 or dd<1: break
            self.box(x-1+k,y+k,z-1+k,ww,1,dd,'deepslate_tiles')
            if ww>2 and dd>2:
                for a in range(x+k,x-1+k+ww-1):
                    self.put(a,y+k,z-1+k,'deepslate_tile_stairs',{'facing':'south'})
                    self.put(a,y+k,z-1+k+dd-1,'deepslate_tile_stairs',{'facing':'north'})
                for c in range(z+k,z-1+k+dd-1):
                    self.put(x-1+k,y+k,c,'deepslate_tile_stairs',{'facing':'east'})
                    self.put(x-1+k+ww-1,y+k,c,'deepslate_tile_stairs',{'facing':'west'})
        for a in (x-1,x+w):
            for c in (z-1,z+d): self.put(a,y+1,c,'deepslate_tile_wall')
    def room(self,x,y,z,w,d,h,wood='dark_oak',roof=True):
        self.box(x,y,z,w,1,d,wood+'_planks')
        self.box(x+1,y+1,z+1,w-2,h-1,d-2,'air')
        for a in range(w):
            for c in range(d):
                if a not in (0,w-1) and c not in (0,d-1): continue
                for q in range(1,h):
                    beam=(a in (0,w-1) and c in (0,d-1)) or q==h-1 or (a+c)%4==0
                    b=wood+'_log' if beam else ('white_terracotta' if q!=2 else 'white_stained_glass')
                    self.put(x+a,y+q,z+c,b)
        self.box(x+w//2,y+1,z,2,2,1,'air')
        self.put(x+2,y+1,z+2,'crafting_table'); self.chest(x+w-3,y+1,z+d-3)
        self.put(x+2,y+2,z+2,'lantern')
        self.put(x+2,y+1,z+d-3,'white_bed',{'part':'foot','facing':'south','occupied':'false'})
        self.put(x+2,y+1,z+d-2,'white_bed',{'part':'head','facing':'south','occupied':'false'})
        if roof: self.roof(x,y+h,z,w,d)
    def torii(self,x,y,z):
        for a in (x-3,x+3): self.box(a,y,z,1,7,1,'red_terracotta')
        self.box(x-4,y+5,z,9,1,1,'red_terracotta'); self.box(x-5,y+7,z,11,1,1,'dark_oak_planks')
        for a in (x-5,x+5): self.put(a,y+8,z,'dark_oak_slab')
    def tree(self,x,y,z,red=False):
        for q in range(8): self.put(x,y+q,z,'cherry_log')
        for a in range(-4,5):
            for c in range(-4,5):
                for q in range(5,10):
                    if a*a+c*c+(q-7)**2*2 <= 19 and (x+a,y+q,z+c) not in self.blocks:
                        self.put(x+a,y+q,z+c,'nether_wart_block' if red else 'cherry_leaves',None if red else {'persistent':'true'})
    def save(self,name):
        palette=[]; ids={}; blocks=[]
        for pos,(b,props,nbt) in sorted(self.blocks.items(),key=lambda e:(e[0][1],e[0][0],e[0][2])):
            key=(b,props)
            if key not in ids:
                ids[key]=len(palette); item={'Name':text(MC+b)}
                if props: item['Properties']=compound({k:text(v) for k,v in props})
                palette.append(item)
            item={'pos':seq(3,list(pos)),'state':integer(ids[key])}
            if nbt: item['nbt']=compound(nbt)
            blocks.append(item)
        value={'DataVersion':integer(3955),'size':seq(3,[self.width,max(y for x,y,z in self.blocks)+1,self.width]),'palette':seq(10,palette),'blocks':seq(10,blocks),'entities':seq(10,self.entities)}
        file=DATA/'structure'/f'{name}.nbt'; file.parent.mkdir(parents=True,exist_ok=True)
        file.write_bytes(gzip.compress(b'\x0a\x00\x00'+payload(10,value),mtime=0))


def village(seed):
    p=Plan(101,seed); r=p.r
    # Low stone footings and a crossing over the ornamental stream.
    p.box(4,1,47,93,3,7,'stone_bricks'); p.box(4,4,49,93,1,3,'gravel')
    p.box(48,1,4,5,3,93,'stone_bricks'); p.box(49,4,4,3,1,93,'gravel')
    spots=[(x,z) for x in (9,29,59,79) for z in (9,29,59,79)]
    r.shuffle(spots)
    for i,(x,z) in enumerate(spots[:12+r.randrange(3)]):
        x+=r.randrange(-1,3); w=r.choice([7,9,11]); d=r.choice([7,9,13]); h=r.choice([4,5,6]); wood=r.choice(['dark_oak','spruce','cherry'])
        p.box(x-1,1,z-1,w+2,3,d+2,'stone_bricks'); p.room(x,4,z,w,d,h,wood)
        # Link each entrance to the nearest east-west street via a staggered lane.
        a=x+w//2
        p.box(a,4,z-2,2,1,2,'gravel')
        for c in range(min(a,50),max(a,50)+1): p.box(c,4,z-2,1,1,1,'gravel')
        p.entity(x+w//2,5,z+3,'villager')
    p.box(8,4,4,42,1,2,'gravel'); p.box(50,4,4,43,1,2,'gravel')
    p.box(9,1,54,8,1,4,'clay'); p.box(9,2,54,8,2,4,'water'); p.box(9,4,55,8,1,2,'spruce_planks'); p.box(17,4,55,33,1,2,'gravel')
    p.torii(50,5,6); p.torii(50,5,94)
    p.box(41,1,39,9,3,9,'stone_bricks'); p.room(42,4,40,7,7,5,'dark_oak'); p.put(45,5,43,'bell')
    for j,(x,z) in enumerate(spots[14:]):
        p.box(x,4,z,9,1,9,'grass_block'); p.tree(x+4,5,z+4,j==0)
        for a in range(x,x+9,2): p.put(a,5,z,'poppy' if j==0 else 'pink_petals')
    return p


def castle(seed):
    p=Plan(125,seed); r=p.r
    tile=r.choice(['deepslate_tiles','polished_blackstone_bricks','dark_prismarine'])
    # 105-block square fortified enclosure, five-level central keep, wet moat.
    p.box(7,0,7,111,1,111,'stone_bricks')
    p.box(7,1,7,111,3,111,'water'); p.box(7,4,7,111,1,111,'air')
    for x,z,w,d in [(7,7,111,1),(7,117,111,1),(7,8,1,109),(117,8,1,109)]: p.box(x,1,z,w,4,d,'stone_bricks')
    p.box(15,1,15,95,4,95,'stone_bricks'); p.box(17,5,17,91,1,91,'gravel')
    for x,z,w,d in [(15,15,95,4),(15,106,95,4),(15,19,4,87),(106,19,4,87)]:
        p.box(x,5,z,w,9,d,'stone_bricks'); p.box(x,14,z,w,1,d,'deepslate_tiles')
        for a in range(x,x+w,3):
            for c in range(z,z+d,3): p.put(a,15,c,'stone_brick_wall')
    for x,z in [(19,19),(95,19),(19,95),(95,95)]:
        p.room(x,5,z,11,11,r.choice([8,9,10])); p.entity(x+5,6,z+5,'pillager')
    p.box(59,5,5,7,1,22,'spruce_planks'); p.box(59,6,15,7,7,4,'air'); p.torii(62,6,22)
    # Stone podium, garden courtyards, and broad keep with successively smaller pagoda roofs.
    p.box(34,5,32,57,4,61,'stone_bricks')
    for n in range(4): p.box(59,5+n,26+n,7,1,4,'stone_bricks')
    for j in range(5):
        w=49-j*8; d=51-j*8; x=62-w//2; z=62-d//2; y=9+j*10
        p.room(x,y,z,w,d,8,r.choice(['dark_oak','spruce','cherry']),False)
        # eaves remain below the next storey's footprint; roof is hollow at the center.
        for k in range(3):
            xx=x-2+k; zz=z-2+k; ww=w+4-2*k; dd=d+4-2*k
            for a in range(xx,xx+ww):
                for c in range(zz,zz+dd):
                    if j==4 or min(a-xx,xx+ww-1-a,c-zz,zz+dd-1-c)<4:
                        p.put(a,y+8+k,c,tile)
        for a in (x-2,x+w+1):
            for c in (z-2,z+d+1): p.put(a,y+9,c,'deepslate_tile_wall')
        # Internal hall, screens, tables, supplies and a continuous central stairwell.
        for a in range(x+4,x+w-3,7):
            for c in (z+4,z+d-5):
                p.put(a,y+1,c,'bookshelf'); p.put(a+1,y+1,c,'barrel'); p.chest(a,y+1,c+1)
                p.put(a,y+2,c,'lantern')
        for a in range(x+5,x+w-5,8):
            p.box(a,y+1,z+5,1,1,3,'red_carpet')
        p.entity(x+4,y+1,z+4,'vindicator')
    # Ladders join all floors; clear holes through the stacked floor plates.
    for y in range(10,58):
        p.put(62,y,62,'ladder',{'facing':'south'}); p.put(62,y,61,'dark_oak_log'); p.put(62,y,63,'air')
    for x,z in [(25,45),(25,75),(99,45),(99,75)]:
        p.box(x-5,6,z-5,11,1,11,'grass_block'); p.tree(x,7,z,r.choice([True,False])); p.entity(x,7,z+4,'pillager')
    return p


def structures(kind, count, spacing, separation, salt):
    names=[]
    for i in range(count):
        name=f'overworld_{kind}_{i}'; (village if kind=='village' else castle)(341+i*7919).save(name); names.append(name)
    name=f'overworld_{kind}'
    write(f'worldgen/template_pool/{name}.json',{'name':NS+name,'fallback':MC+'empty','elements':[{'weight':1,'element':{'element_type':MC+'single_pool_element','location':NS+n,'processors':NS+'overworld_garden','projection':'rigid'}} for n in names]})
    write(f'worldgen/structure/{name}.json',{'type':MC+'jigsaw','biomes':'#'+NS+'overworld_'+kind+'_biomes','step':'surface_structures','spawn_overrides':{},'terrain_adaptation':'beard_box','start_pool':NS+name,'size':1,'start_height':{'absolute':-3},'project_start_to_heightmap':'WORLD_SURFACE_WG','max_distance_from_center':112,'use_expansion_hack':False})
    write(f'worldgen/structure_set/{name}.json',{'structures':[{'structure':NS+name,'weight':1}],'placement':{'type':MC+'random_spread','spacing':spacing,'separation':separation,'salt':salt,'exclusion_zone':{'other_set': MC+'villages' if kind=='village' else NS+'overworld_village','chunk_count':8}}})
    write(f'tags/worldgen/biome/overworld_{kind}_biomes.json',{'replace':False,'values':[NS+'overworld_crimson_grove',NS+'overworld_sakura_hills',MC+'plains',MC+'meadow']})


def biomes():
    jar=next((ROOT/'build/moddev/artifacts').glob('*client-extra*'))
    with zipfile.ZipFile(jar) as z:
        for name,base,tree in [('crimson_grove','forest','maple'),('sakura_hills','meadow','sakura')]:
            data=json.loads(z.read(f'data/minecraft/worldgen/biome/{base}.json'))
            data['features'][9].insert(0,NS+'overworld_'+tree)
            data['effects']['grass_color']=0x8caa58 if tree=='maple' else 0x91bc70
            data['effects']['foliage_color']=0xa5a052 if tree=='maple' else 0x83b66a
            write(f'worldgen/biome/overworld_{name}.json',data)
            write(f'worldgen/configured_feature/overworld_{tree}.json',{'type':NS+'overworld_'+tree,'config':{}})
            write(f'worldgen/placed_feature/overworld_{tree}.json',{'feature':NS+'overworld_'+tree,'placement':[{'type':MC+'count','count':8},{'type':MC+'in_square'},{'type':MC+'heightmap','heightmap':'WORLD_SURFACE_WG'},{'type':MC+'biome'}]})

if __name__=='__main__':
    write('worldgen/processor_list/overworld_garden.json',{'processors':[{'processor_type':NS+'overworld_garden'}]})
    structures('village',8,70,24,18342831)
    structures('castle',3,110,38,18342832)
    biomes()
    write('loot_table/chests/overworld_supplies.json',{'type':MC+'chest','pools':[{'rolls':{'min':3,'max':6},'entries':[{'type':MC+'item','name':MC+item,'weight':weight,'functions':[{'function':MC+'set_count','count':{'min':1,'max':count}}]} for item,weight,count in [('bread',12,8),('iron_ingot',8,5),('arrow',10,16),('emerald',4,3),('gold_ingot',4,4),('cooked_beef',8,7),('diamond',1,1)]]}]})



