"""Make a single offline file for a WebGL-capable browser."""
from pathlib import Path
from base64 import b64encode
import re
root=Path(__file__).resolve().parent
assets=root/'assets'
def read(name):
    return (assets/name).read_text(encoding='utf8')
html=read('index.html')
css=re.sub(r'url\(([^)]+\.ttf)\)',lambda m:"url(data:font/ttf;base64,"+b64encode((assets/m[1]).read_bytes()).decode('ascii')+")",read('style.css'))
html=html.replace('<link rel="stylesheet" href="style.css">','<style>'+css+'</style>')
html=re.sub(r'<script src="([^"]+)"></script>',lambda m:'<script>'+read(m[1]).replace('</script',r'<\/script')+'</script>',html)
notices='\n'.join([read('../LICENSE'),read('THREE-LICENSE.txt'),read('barlowcondensed-LICENSE.txt'),read('inter-LICENSE.txt')])
html=html.replace('</body>','<script type="text/plain" id="notices">'+notices+'</script></body>')
(root/'NorthFPV-1.1.html').write_text(html,encoding='utf8')
