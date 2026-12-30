"""Fetches the two typefaces of the drawings from Google Fonts into fonts/ (both under the SIL Open Font License)."""
import os, re, urllib.request
os.chdir(os.path.dirname(os.path.abspath(__file__))); os.makedirs('fonts', exist_ok=True)
get = lambda u: urllib.request.urlopen(urllib.request.Request(u, headers={'User-Agent': 'Mozilla/4.0'}), timeout=60).read()
for name, query in (('Alexandria', 'Alexandria:wght@300;400;500;600;700'), ('ReemKufi', 'Reem+Kufi:wght@500;700')):
    css = get('https://fonts.googleapis.com/css2?family=' + query).decode()
    for weight, url in re.findall(r"font-weight: (\d+);\s*src: url\((https://fonts\.gstatic\.com/[^)]+\.ttf)\)", css):
        open('fonts/%s-%s.ttf' % (name, weight), 'wb').write(get(url)); print(name, weight)
