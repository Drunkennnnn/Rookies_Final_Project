"""Prepare an isolated 7b6a2ca single-WAR comparison copy without switching branches."""
from pathlib import Path
import io, shutil, subprocess, zipfile

workspace=Path(__file__).resolve().parents[2]
destination=workspace/'.local/step4-baseline'
if destination.exists():
    raise SystemExit('Baseline already exists; keep it intact or explicitly choose a new comparison workspace.')
archive=subprocess.check_output(['git','-C',str(workspace),'archive','--format=zip','7b6a2ca','app'])
with zipfile.ZipFile(io.BytesIO(archive)) as files:
    for entry in files.infolist():
        target=destination/entry.filename
        assert target.resolve().is_relative_to(destination.resolve())
        files.extract(entry,destination)
for old,new in {
    'common/src/main/resources/config/spring/context-datasource.xml':'src/main/resources/config/spring/context-datasource.xml',
    'shared-web/src/main/webapp/WEB-INF/config/action-servlet.xml':'src/main/webapp/WEB-INF/config/action-servlet.xml',
    'shared-web/src/main/webapp/WEB-INF/tiles/header.jsp':'src/main/webapp/WEB-INF/tiles/header.jsp',
    'shared-web/src/main/webapp/WEB-INF/views/login/loginForm.jsp':'src/main/webapp/WEB-INF/views/login/loginForm.jsp',
    'shared-web/src/main/webapp/WEB-INF/views/loginCallback.jsp':'src/main/webapp/WEB-INF/views/loginCallback.jsp',
}.items():
    target=destination/'app'/new
    target.parent.mkdir(parents=True,exist_ok=True)
    shutil.copy2(workspace/'app'/old,target)
print('Prepared baseline from 7b6a2ca and copied five local settings; values were not printed.')
