"""Run the original audited trace checker on Windows ZIP path separators without modifying raw bytes."""
import zipfile,runpy,sys
from pathlib import Path
original=zipfile.ZipFile
class WindowsZip(original):
    def namelist(self):
        names=[n.replace('\\','/') for n in super().namelist()]
        if len(set(names))!=len(names):raise ValueError('duplicate normalized member')
        return names
    def read(self,name,*args,**kwargs):
        if isinstance(name,str) and name not in self.NameToInfo:name=name.replace('/','\\')
        return super().read(name,*args,**kwargs)
zipfile.ZipFile=WindowsZip
script,*args=sys.argv[1:];sys.argv=[script,*args];runpy.run_path(script,run_name='__main__')
