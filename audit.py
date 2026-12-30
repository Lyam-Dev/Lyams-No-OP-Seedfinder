#!/usr/bin/env python3
"""Verify the release archives contain only the intended project classes/resources."""
import hashlib,json,pathlib,zipfile
root=pathlib.Path(__file__).resolve().parent
jars=sorted((root/'build/jars').glob('*.jar'))
assert len(jars)==7,len(jars)
allowed={'fabric.mod.json','seedfinder.mixins.json','META-INF/MANIFEST.MF','LICENSE','assets/seedfinder/bedrock.cl'}
for jar in jars:
    with zipfile.ZipFile(jar) as z:
        assert z.testzip() is None
        names=z.namelist()
        assert len(names)==len(set(names))
        m=json.loads(z.read('fabric.mod.json'))
        assert m['version']=='1.0.0' and m['license']=='LicenseRef-Public-Domain' and m['environment']=='client'
        assert m['name']=="Lyam's No-OP seedfinder"
        assert 'authors' not in m and 'contributors' not in m and 'jars' not in m
        for n in names:
            assert n in allowed or (n.endswith('.class') and n.startswith(('seedfinder/shared/','seedfinder/math/','seedfinder/fungus/','seedfinder/dungeon/','seedfinder/legacy/','seedfinder/portable/','seedfinder/bedrock/','seedfinder/modern/'))),n
            if n.endswith('.class'):
                b=z.read(n)
                for forbidden in (b'com/seedfinding/',b'org/jocl/',b'com/seedfinding',b'seedfinder/cracker/',b'seedfinder/finder/',b'net/ornithemc/osl/',b'latticg',b'com.github.kaptainwutax',b'kaptainwutax'):
                    assert forbidden not in b,(jar.name,n,forbidden)
        assert z.read('LICENSE')==(root/'LICENSE').read_bytes()
    print('PASS',jar.name,len(names),'entries',hashlib.sha256(jar.read_bytes()).hexdigest())
