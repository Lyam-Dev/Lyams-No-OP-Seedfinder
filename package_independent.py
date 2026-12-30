"""Build only independently maintained source sets; no inherited binary templates."""
import json, pathlib, zipfile, os
root=pathlib.Path(__file__).resolve().parent
classes=pathlib.Path(os.environ.get('CLASS_DIR',root/'build/classes'))
out=pathlib.Path(os.environ.get('JAR_DIR',root/'build/jars'));out.mkdir(parents=True,exist_ok=True)
versions=['1.8-1.12.2','1.13-1.13.2','1.14-1.17.1','1.18-1.21.11','26.1-26.2','26.3','26.4+']
for v in versions:
    early=v in versions[:2];legacy=v in versions[:3];official=v.startswith('26.')
    keys=({'1.8-1.12.2':'>=1.8 <=1.12.2','1.13-1.13.2':'>=1.13 <=1.13.2','1.14-1.17.1':'>=1.14 <=1.17.1','1.18-1.21.11':'>=1.18 <=1.21.11','26.1-26.2':'>=26.1 <=26.2','26.4+':'>=26.4'})
    mixins=(['EarlyChat','EarlyTick']+(['EarlySuggestions'] if v=='1.13-1.13.2' else [])) if early else (['Tick','Chat','Suggestions'] if legacy else (['TickOfficial','NetworkOfficial'] if official else ['TickIntermediary','PlayerIntermediary','NetworkIntermediary']))
    m={'schemaVersion':1,'id':'noop_seed_finder','version':'1.0.0','name':"Lyam's No-OP seedfinder",'description':'Guided local seed recovery using observations of loaded terrain. /seedfinder start.','license':'LicenseRef-Public-Domain','environment':'client',
       'depends':{'fabricloader':'>=0.18.4' if early else '>=0.18.0' if legacy else '>=0.20.1' if official else '>=0.14.0','minecraft':keys.get(v,v),'java':'>=8' if legacy else '>=25' if official else '>=17'},
       'mixins':['seedfinder.mixins.json']}
    if not early:m['entrypoints']={'client':['seedfinder.legacy.LegacyMod' if legacy else 'seedfinder.portable.PortableMod']}
    mix={'required':True,'minVersion':'0.8','package':'seedfinder.'+('legacy' if legacy else 'portable')+'.hooks','compatibilityLevel':'JAVA_8' if legacy else 'JAVA_17','client':mixins,'injectors':{'defaultRequire':1}}
    dest=out/f'Lyams-No-OP-Seedfinder-{v}.jar'
    with zipfile.ZipFile(dest,'w',zipfile.ZIP_DEFLATED) as z:
        z.writestr('fabric.mod.json',json.dumps(m,indent=2))
        z.writestr('seedfinder.mixins.json',json.dumps(mix,indent=2))
        z.writestr('META-INF/MANIFEST.MF','Manifest-Version: 1.0\n\n')
        z.write(root/'LICENSE','LICENSE')
        for d in ['shared','legacy' if legacy else 'portable']+(['modern-26.1' if v=='26.1-26.2' else 'modern-'+v.rstrip('+')] if official else []):
            for f in sorted((classes/d/'seedfinder').rglob('*.class')):
                rel=f.relative_to(classes/d).as_posix()
                if '/hooks/' in rel and f.stem not in mixins:continue
                if early and v!='1.13-1.13.2' and f.stem=='LegacyCommandTree':continue
                if rel.startswith('seedfinder/modern/') and f.stem.endswith('Test'):continue
                z.write(f,rel)
        if not legacy:z.write(root/'src/main/resources/assets/seedfinder/bedrock.cl','assets/seedfinder/bedrock.cl')
    with zipfile.ZipFile(dest) as z:
        assert z.testzip() is None
        assert len(z.namelist())==len(set(z.namelist()))
        assert not any(n.endswith('.jar') or (n.endswith('.class') and not n.startswith('seedfinder/')) for n in z.namelist())
        print(v,len(z.namelist()),dest.stat().st_size,'bytes; no bundled dependencies')
